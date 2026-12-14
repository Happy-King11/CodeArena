package com.codearena.codearenabackendforumservice.service.impl;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import lombok.extern.slf4j.Slf4j;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmodel.model.dto.forum.*;
import com.codearena.codearenabackendforumservice.service.ForumService;
import com.codearena.codearenabackendforumservice.mapper.*;
import com.codearena.codearenabackendserviceclient.manager.CacheManager;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.redis.core.ZSetOperations;

@Service
@Slf4j
public class ForumServiceImpl extends ServiceImpl<ForumPostMapper, ForumPost> implements ForumService {

    @Resource
    private ForumCommentMapper forumCommentMapper;

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private QuestionFeignClient questionFeignClient;

    @Resource
    private MallFeignClient mallFeignClient;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private JdbcTemplate db;

    private void valid(String title, String content) {
        throwIf(StringUtils.isAnyBlank(title, content) || title.length() > 128 || content.length() > 65535, PARAMS_ERROR);
    }

    @Override
    public long publish(PostAddRequest request, long uid) {
        valid(request.getTitle(), request.getContent());
        if (request.getQuestionId() != null) {
            throwIf(questionFeignClient.getQuestionById(request.getQuestionId()) == null, NOT_FOUND_ERROR);
        }
        ForumPost post = new ForumPost();
        org.springframework.beans.BeanUtils.copyProperties(request, post);
        post.setUserId(uid);
        post.setStatus(request.getQuestionId() == null ? "PUBLIC" : "PENDING");
        throwIf(!save(post), OPERATION_ERROR);
        if ("PUBLIC".equals(post.getStatus())) {
            push(post);
        }
        return post.getId();
    }

    private void checkOwner(Long owner, User user) {
        throwIf(!owner.equals(user.getId()) && !userFeignClient.isAdmin(user), NO_AUTH_ERROR);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean edit(PostEditRequest request, User user) {
        valid(request.getTitle(), request.getContent());
        ForumPost post = baseMapper.lockPost(request.getId());
        throwIf(post == null, NOT_FOUND_ERROR);
        checkOwner(post.getUserId(), user);
        post.setTitle(request.getTitle());
        post.setContent(request.getContent());
        if (post.getQuestionId() != null) {
            post.setStatus("PENDING");
            post.setFeatured(false);
        }
        return updateById(post);
    }

    @Override
    public boolean delete(long id, User user) {
        ForumPost post = getById(id);
        throwIf(post == null, NOT_FOUND_ERROR);
        checkOwner(post.getUserId(), user);
        return removeById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean review(long id, boolean visible, boolean featured) {
        ForumPost post = baseMapper.lockPost(id);
        throwIf(post == null, NOT_FOUND_ERROR);
        throwIf(featured && (!visible || post.getQuestionId() == null), PARAMS_ERROR);
        boolean publish = visible && !"PUBLIC".equals(post.getStatus());
        post.setStatus(visible ? "PUBLIC" : "HIDDEN");
        post.setFeatured(featured);
        throwIf(!updateById(post), OPERATION_ERROR);
        if (publish) {
            push(post);
        }
        return true;
    }

    @Scheduled(fixedDelay = 10000)
    public void award() {
        for (ForumPost post : lambdaQuery().eq(ForumPost::getStatus, "PUBLIC")
                .eq(ForumPost::getFeatured, true).eq(ForumPost::getRewarded, false).last("LIMIT 30").list()) {
            if (mallFeignClient.featured(post.getId())) {
                lambdaUpdate().eq(ForumPost::getId, post.getId()).set(ForumPost::getRewarded, true).update();
            }
        }
    }

    @Override
    public ForumPost detail(long id) {
        ForumPost post = getById(id);
        throwIf(post == null || !"PUBLIC".equals(post.getStatus()), NOT_FOUND_ERROR);
        return post;
    }

    @Override
    public Page<ForumPost> search(PostQueryRequest query, User user) {
        QueryWrapper<ForumPost> wrapper = new QueryWrapper<>();
        wrapper.eq("status", "PUBLIC").eq(query.getQuestionId() != null, "questionId", query.getQuestionId())
                .eq(query.getUserId() != null, "userId", query.getUserId())
                .like(StringUtils.isNotBlank(query.getKeyword()), "title", query.getKeyword());
        if (Boolean.TRUE.equals(query.getFavourite())) {
            wrapper.apply("id IN (SELECT postId FROM forum_favour WHERE userId={0})", user.getId());
        }
        if (Boolean.TRUE.equals(query.getHot())) {
            wrapper.orderByDesc("thumbNum");
        }
        return page(PageUtils.getPage(query), wrapper.orderByDesc("id"));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long comment(CommentAddRequest request, long uid) {
        throwIf(request.getPostId() == null || StringUtils.isBlank(request.getContent())
                || request.getContent().length() > 4096, PARAMS_ERROR);
        ForumPost post = detail(request.getPostId());
        long target = post.getUserId();
        if (request.getParentId() != null) {
            ForumComment parent = forumCommentMapper.selectById(request.getParentId());
            throwIf(parent == null || !parent.getPostId().equals(post.getId()), PARAMS_ERROR);
            target = parent.getUserId();
        }
        ForumComment comment = new ForumComment();
        org.springframework.beans.BeanUtils.copyProperties(request, comment);
        comment.setUserId(uid);
        throwIf(forumCommentMapper.insert(comment) != 1, OPERATION_ERROR);
        long receiver = target;
        if (receiver != uid) {
            CacheManager.afterCommit(() -> userFeignClient.notifyUser(receiver, "reply:" + comment.getId(),
                    "帖子有新回复 " + post.getId()));
        }
        return comment.getId();
    }

    @Override
    public Page<ForumComment> comments(CommentQueryRequest query) {
        throwIf(query.getPostId() == null, PARAMS_ERROR);
        detail(query.getPostId());
        return forumCommentMapper.selectPage(PageUtils.getPage(query),
                new QueryWrapper<ForumComment>().eq("postId", query.getPostId()).orderByAsc("id"));
    }

    @Override
    public boolean removeComment(long id, User user) {
        ForumComment comment = forumCommentMapper.selectById(id);
        throwIf(comment == null, NOT_FOUND_ERROR);
        checkOwner(comment.getUserId(), user);
        return forumCommentMapper.deleteById(id) == 1;
    }

    private void visible(long id, boolean comment) {
        if (comment) {
            ForumComment reply = forumCommentMapper.selectById(id);
            throwIf(reply == null, NOT_FOUND_ERROR);
            detail(reply.getPostId());
        } else {
            detail(id);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean mark(long id, String type, boolean active, long uid) {
        boolean comment = "comment".equals(type);
        boolean favourite = "favour".equals(type);
        visible(id, comment);
        String table = favourite ? "forum_favour" : comment ? "forum_comment_thumb" : "forum_thumb";
        String column = comment ? "commentId" : "postId";
        int changed = db.update(active ? "INSERT IGNORE INTO " + table + "(" + column + ",userId) VALUES(?,?)"
                : "DELETE FROM " + table + " WHERE " + column + "=? AND userId=?", id, uid);
        if (changed == 1 && !favourite) {
            String entity = comment ? "forum_comment" : "forum_post";
            throwIf(db.update("UPDATE " + entity + " SET thumbNum=thumbNum+? WHERE id=? AND isDelete=0",
                    active ? 1 : -1, id) != 1, NOT_FOUND_ERROR);
            CacheManager.afterCommit(() -> {
                redis.delete("codearena:thumb:" + type + ":" + id);
                if (!comment) {
                    redis.opsForZSet().add("codearena:forum:hot", Long.toString(id), detail(id).getThumbNum());
                }
            });
        }
        return true;
    }

    @Override
    public Map<String, Object> likes(long id, boolean comment, long uid) {
        visible(id, comment);
        String key = "codearena:thumb:" + (comment ? "comment:" : "post:") + id;
        if (!Boolean.TRUE.equals(redis.hasKey(key))) {
            String sql = comment ? "forum_comment_thumb WHERE commentId=?" : "forum_thumb WHERE postId=?";
            db.query("SELECT userId,createTime FROM " + sql, (org.springframework.jdbc.core.RowCallbackHandler)
                    rs -> redis.opsForZSet().add(key, rs.getString(1), rs.getTimestamp(2).getTime()), id);
            redis.expire(key, Duration.ofMinutes(30));
        }
        return Map.of("liked", redis.opsForZSet().score(key, Long.toString(uid)) != null,
                "userIds", redis.opsForZSet().reverseRange(key, 0, 99));
    }

    private void push(ForumPost post) {
        CacheManager.afterCommit(() -> {
            long now = System.currentTimeMillis();
            for (long fan : userFeignClient.fans(post.getUserId())) {
                redis.opsForZSet().add("codearena:feed:" + fan, post.getId().toString(), now);
            }
        });
    }

    @Override
    public Map<String, Object> feed(long uid, Long max, Integer offset) {
        long cursor = max == null ? Long.MAX_VALUE : max;
        int skip = offset == null ? 0 : offset;
        throwIf(skip < 0 || cursor < 0, PARAMS_ERROR);
        Set<ZSetOperations.TypedTuple<String>> tuples = redis.opsForZSet().reverseRangeByScoreWithScores(
                "codearena:feed:" + uid, 0, cursor, skip, 10);
        List<ForumPost> posts = new ArrayList<>();
        for (ZSetOperations.TypedTuple<String> tuple : tuples) {
            long score = tuple.getScore().longValue();
            skip = score == cursor ? skip + 1 : 1;
            cursor = score;
            ForumPost post = getById(Long.valueOf(tuple.getValue()));
            if (post != null && "PUBLIC".equals(post.getStatus())) {
                posts.add(post);
            }
        }
        return Map.of("records", posts, "max", cursor, "offset", skip, "hasMore", tuples.size() == 10);
    }
}
