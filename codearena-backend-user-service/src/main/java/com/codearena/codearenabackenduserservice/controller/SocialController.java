package com.codearena.codearenabackenduserservice.controller;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.annotation.AuthCheck;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendcommon.constant.UserConstant;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackenduserservice.service.SocialService;

@RestController
@RequestMapping("")
public class SocialController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private SocialService socialService;

    @PostMapping("/follow/do")
    public BaseResponse<Boolean> followDo(@RequestParam(value = "followId", required = true) long followId,
            @RequestParam(value = "active", required = true) boolean active,
            HttpServletRequest request) {
        return ResultUtils.success(socialService.follow(userFeignClient.getLoginUser(request).getId(), followId, active));
    }

    @GetMapping("/follow/list")
    public BaseResponse<List<Long>> followList(@RequestParam(value = "userId", required = true) long userId,
            @RequestParam(value = "fans", required = true) boolean fans) {
        return ResultUtils.success(socialService.followList(userId, fans));
    }

    @GetMapping("/follow/common")
    public BaseResponse<Set<String>> followCommon(@RequestParam(value = "userId", required = true) long userId,
            HttpServletRequest request) {
        return ResultUtils.success(socialService.common(userFeignClient.getLoginUser(request).getId(), userId));
    }

    @GetMapping("/profile")
    public BaseResponse<Map<String, Object>> profile(@RequestParam(value = "userId", required = true) long userId) {
        return ResultUtils.success(socialService.profile(userId));
    }

    @GetMapping("/message/list")
    public BaseResponse<List<Map<String, Object>>> messageList(HttpServletRequest request) {
        return ResultUtils.success(socialService.messages(userFeignClient.getLoginUser(request).getId()));
    }

    @PostMapping("/message/read")
    public BaseResponse<Boolean> messageRead(@RequestParam(value = "id", required = true) long id,
            HttpServletRequest request) {
        return ResultUtils.success(socialService.read(userFeignClient.getLoginUser(request).getId(), id));
    }

    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @GetMapping("/stats/uv")
    public BaseResponse<Long> dailyVisitors() {
        return ResultUtils.success(socialService.visitors());
    }
}
