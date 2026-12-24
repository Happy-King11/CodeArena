package com.codearena.codearenabackendforumservice.service;

import com.codearena.codearenabackendmodel.model.dto.forum.*;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import java.util.*;

public interface ForumService extends IService<ForumPost> {
    long publish(PostAddRequest request, long uid);
    boolean edit(PostEditRequest request, User user);
    boolean delete(long id, User user);
    boolean review(long id, boolean visible, boolean featured);
    ForumPost detail(long id);
    Page<ForumPost> search(PostQueryRequest query, User user);
    long comment(CommentAddRequest request, long uid);
    Page<ForumComment> comments(CommentQueryRequest query);
    boolean removeComment(long id, User user);
    boolean mark(long id, String type, boolean active, long uid);
    Map<String, Object> likes(long id, boolean comment, long uid);
    Map<String, Object> feed(long uid, Long max, Integer offset);
}
