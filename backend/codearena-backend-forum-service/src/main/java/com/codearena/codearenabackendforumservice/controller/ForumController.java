package com.codearena.codearenabackendforumservice.controller;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.annotation.AuthCheck;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendcommon.constant.UserConstant;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmodel.model.dto.forum.*;
import com.codearena.codearenabackendforumservice.service.ForumService;

@RestController
@RequestMapping("")
public class ForumController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private ForumService forumService;

    @PostMapping("/post/add")
    public BaseResponse<Long> postAdd(@RequestBody PostAddRequest request,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.publish(request, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/post/edit")
    public BaseResponse<Boolean> postEdit(@RequestBody PostEditRequest request,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.edit(request, userFeignClient.getLoginUser(httpRequest)));
    }

    @PostMapping("/post/delete")
    public BaseResponse<Boolean> postDelete(@RequestParam(value = "id", required = true) long id,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.delete(id, userFeignClient.getLoginUser(httpRequest)));
    }

    @PostMapping("/post/review")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> postReview(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "visible", required = true) boolean visible,
            @RequestParam(value = "featured", required = true) boolean featured) {
        return ResultUtils.success(forumService.review(id, visible, featured));
    }

    @PostMapping("/post/pending")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<ForumPost>> postPending(@RequestBody PageRequest query) {
        return ResultUtils.success(forumService.page(PageUtils.getPage(query), new QueryWrapper<ForumPost>().eq("status", "PENDING")));
    }

    @GetMapping("/post/get")
    public BaseResponse<ForumPost> postGet(@RequestParam(value = "id", required = true) long id) {
        return ResultUtils.success(forumService.detail(id));
    }

    @PostMapping("/post/list/page")
    public BaseResponse<Page<ForumPost>> postListPage(@RequestBody PostQueryRequest query,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.search(query, Boolean.TRUE.equals(query.getFavourite()) ? userFeignClient.getLoginUser(httpRequest) : null));
    }

    @PostMapping("/comment/add")
    public BaseResponse<Long> commentAdd(@RequestBody CommentAddRequest request,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.comment(request, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/comment/list/page")
    public BaseResponse<Page<ForumComment>> commentListPage(@RequestBody CommentQueryRequest query) {
        return ResultUtils.success(forumService.comments(query));
    }

    @PostMapping("/comment/delete")
    public BaseResponse<Boolean> commentDelete(@RequestParam(value = "id", required = true) long id,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.removeComment(id, userFeignClient.getLoginUser(httpRequest)));
    }

    @PostMapping("/thumb/do")
    public BaseResponse<Boolean> thumbDo(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "active", required = true) boolean active,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.mark(id, "post", active, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/comment/thumb")
    public BaseResponse<Boolean> commentThumb(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "active", required = true) boolean active,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.mark(id, "comment", active, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/favour/do")
    public BaseResponse<Boolean> favourDo(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "active", required = true) boolean active,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.mark(id, "favour", active, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @GetMapping("/thumb/list")
    public BaseResponse<Map<String, Object>> thumbList(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "comment", required = true) boolean comment,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.likes(id, comment, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @GetMapping("/feed/list")
    public BaseResponse<Map<String, Object>> feedList(@RequestParam(value = "max", required = false) Long max,
            @RequestParam(value = "offset", required = false) Integer offset,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(forumService.feed(userFeignClient.getLoginUser(httpRequest).getId(), max, offset));
    }
}
