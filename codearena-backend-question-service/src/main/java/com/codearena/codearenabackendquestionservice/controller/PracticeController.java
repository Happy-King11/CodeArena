package com.codearena.codearenabackendquestionservice.controller;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.time.*;
import java.util.*;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendquestionservice.service.PracticeService;

@RestController
@RequestMapping("")
public class PracticeController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private PracticeService practiceService;

    @GetMapping("/daily/get")
    public BaseResponse<QuestionVO> dailyGet() {
        return ResultUtils.success(practiceService.daily());
    }

    @PostMapping("/thumb/do")
    public BaseResponse<Boolean> thumbDo(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "active", required = true) boolean active,
            HttpServletRequest request) {
        return ResultUtils.success(practiceService.mark(userFeignClient.getLoginUser(request).getId(), id, false, active));
    }

    @PostMapping("/favour/do")
    public BaseResponse<Boolean> favourDo(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "active", required = true) boolean active,
            HttpServletRequest request) {
        return ResultUtils.success(practiceService.mark(userFeignClient.getLoginUser(request).getId(), id, true, active));
    }

    @GetMapping("/favour/list")
    public BaseResponse<List<Long>> favourList(HttpServletRequest request) {
        return ResultUtils.success(practiceService.list(userFeignClient.getLoginUser(request).getId(), false));
    }

    @GetMapping("/solve/list")
    public BaseResponse<List<Long>> solveList(HttpServletRequest request) {
        return ResultUtils.success(practiceService.list(userFeignClient.getLoginUser(request).getId(), true));
    }

    @GetMapping("/stats")
    public BaseResponse<Map<String, Object>> stats(HttpServletRequest request) {
        return ResultUtils.success(practiceService.stats(userFeignClient.getLoginUser(request).getId()));
    }
}
