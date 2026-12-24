package com.codearena.codearenabackendmallservice.service.impl;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Value;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import static com.codearena.codearenabackendcommon.exception.ThrowUtils.throwIf;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmallservice.mapper.PointRecordMapper;
import com.codearena.codearenabackendmallservice.service.PointService;
import com.codearena.codearenabackendserviceclient.manager.CacheManager;
import com.codearena.codearenabackendmodel.model.codesandbox.JudgeInfo;
import com.codearena.codearenabackendmodel.model.enums.*;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import cn.hutool.json.JSONUtil;
import org.springframework.data.redis.connection.BitFieldSubCommands;

@Service
public class PointServiceImpl extends ServiceImpl<PointRecordMapper, PointRecord> implements PointService {

    @Resource
    private QuestionFeignClient questionFeignClient;

    @Resource
    private ForumFeignClient forumFeignClient;

    @Resource
    private StringRedisTemplate redis;

    @Resource
    private JdbcTemplate db;

    @Value("${points.sign:1}")
    private int signPoints;

    @Value("${points.week:10}")
    private int week;

    @Value("${points.daily:5}")
    private int daily;

    @Value("${points.featured:20}")
    private int featuredPoints;

    @Value("${points.solve:5,10,20}")
    private int[] rewards;

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final String RANK = "codearena:points:rank";

    @Override
    public long getBalance(long userId) {
        return Optional.ofNullable(baseMapper.getBalance(userId)).orElse(0L);
    }

    @Override
    public List<String> rank() {
        if (!Boolean.TRUE.equals(redis.hasKey(RANK))) {
            db.query("SELECT userId,balance FROM point_account", (org.springframework.jdbc.core.RowCallbackHandler)
                    rs -> redis.opsForZSet().add(RANK, rs.getString(1), rs.getLong(2)));
        }
        return new ArrayList<>(redis.opsForZSet().reverseRange(RANK, 0, 99));
    }

    private String key(long userId, LocalDate date) {
        return "codearena:sign:{" + userId + "}:" + date.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMM"));
    }

    /** 从数据库恢复当月位图，按月向前统计连续签到。 */
    @Override
    public int streak(long userId) {
        int days = 0;
        LocalDate date = LocalDate.now(ZONE);
        while (true) {
            String key = key(userId, date);
            int width = date.getDayOfMonth();
            if (!Boolean.TRUE.equals(redis.hasKey(key))) {
                LocalDate start = date.withDayOfMonth(1);
                for (int day : db.queryForList("SELECT DAY(signDate) FROM user_sign WHERE userId=? AND signDate>=? AND signDate<?",
                        Integer.class, userId, start, start.plusMonths(1))) {
                    redis.opsForValue().setBit(key, day - 1, true);
                }
            }
            long value = redis.opsForValue().bitField(key, BitFieldSubCommands.create()
                    .get(BitFieldSubCommands.BitFieldType.unsigned(width)).valueAt(0)).get(0);
            int ones = Long.numberOfTrailingZeros(~value);
            days += ones;
            if (ones < width) {
                return days;
            }
            date = date.withDayOfMonth(1).minusDays(1);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean sign(long userId) {
        LocalDate today = LocalDate.now(ZONE);
        lockAccount(userId);
        if (db.update("INSERT IGNORE INTO user_sign(userId,signDate) VALUES(?,?)", userId, today) == 0) {
            return false;
        }
        changePoints(userId, "SIGN", today.toString(), signPoints);
        if (db.queryForObject("SELECT COUNT(*) FROM user_sign WHERE userId=? AND signDate BETWEEN ? AND ?",
                Integer.class, userId, today.minusDays(6), today) == 7) {
            // 每连续七天奖励一次，按上次断签日确定周期。
            int count = 0;
            for (java.sql.Date date : db.queryForList("SELECT signDate FROM user_sign WHERE userId=? ORDER BY signDate DESC",
                    java.sql.Date.class, userId)) {
                if (!today.minusDays(count).equals(date.toLocalDate())) {
                    break;
                }
                count++;
            }
            if (count % 7 == 0) {
                changePoints(userId, "WEEK", today.toString(), week);
            }
        }
        CacheManager.afterCommit(() -> {
            String key = key(userId, today);
            redis.delete(key);
            streak(userId);
        });
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean reward(long submitId, Long loginUserId) {
        QuestionSubmit submit = questionFeignClient.getQuestionSubmitById(submitId);
        throwIf(submit == null, NOT_FOUND_ERROR);
        throwIf(loginUserId != null && !loginUserId.equals(submit.getUserId()), NO_AUTH_ERROR);
        if (!QuestionSubmitStatusEnum.SUCCEED.getValue().equals(submit.getStatus()) ||
                !JudgeInfoMessageEnum.ACCEPTED.getValue().equals(JSONUtil.toBean(submit.getJudgeInfo(), JudgeInfo.class).getMessage())) {
            return false;
        }
        long uid = submit.getUserId();
        Question question = questionFeignClient.getQuestionById(submit.getQuestionId());
        if (question == null || question.getUserId() == uid) {
            return true;
        }
        String date = submit.getCreateTime().toInstant().atZone(ZONE).toLocalDate().toString();
        boolean isDaily = questionFeignClient.daily(question.getId(), date);
        lockAccount(uid);
        creditOnce(uid, "ACCEPTED", question.getId().toString(), rewards[question.getDifficulty() - 1]);
        if (isDaily) {
            creditOnce(uid, "DAILY", date, daily);
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean featured(long postId) {
        ForumPost post = forumFeignClient.featured(postId);
        throwIf(post == null || !Boolean.TRUE.equals(post.getFeatured()) || !"PUBLIC".equals(post.getStatus())
                || post.getQuestionId() == null, PARAMS_ERROR);
        lockAccount(post.getUserId());
        creditOnce(post.getUserId(), "FEATURED", String.valueOf(postId), featuredPoints);
        return true;
    }

    private void creditOnce(long userId, String type, String id, int amount) {
        if (lambdaQuery().eq(PointRecord::getUserId, userId).eq(PointRecord::getBizType, type)
                .eq(PointRecord::getBizId, id).count() == 0) {
            changePoints(userId, type, id, amount);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public long lockAccount(long userId) {
        baseMapper.ensureAccount(userId);
        return baseMapper.lockBalance(userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void changePoints(long userId, String bizType, String bizId, int amount) {
        throwIf(baseMapper.changeBalance(userId, amount) != 1, OPERATION_ERROR, "积分不足");
        PointRecord record = new PointRecord();
        record.setUserId(userId);
        record.setBizType(bizType);
        record.setBizId(bizId);
        record.setAmount(amount);
        throwIf(!save(record), OPERATION_ERROR);
        CacheManager.afterCommit(() -> redis.opsForZSet().add(RANK, Long.toString(userId), getBalance(userId)));
    }
}
