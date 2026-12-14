package com.codearena.codearenabackendmallservice.controller;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.exception.*;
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
import com.codearena.codearenabackendmallservice.service.PointService;

@RestController
@RequestMapping("/point")
public class PointController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private PointService pointService;

    @PostMapping("/sign")
    public BaseResponse<Boolean> sign(HttpServletRequest request) {
        return ResultUtils.success(pointService.sign(userFeignClient.getLoginUser(request).getId()));
    }

    @GetMapping("/balance")
    public BaseResponse<Long> balance(HttpServletRequest request) {
        return ResultUtils.success(pointService.getBalance(userFeignClient.getLoginUser(request).getId()));
    }

    @GetMapping("/streak")
    public BaseResponse<Integer> streak(HttpServletRequest request) {
        return ResultUtils.success(pointService.streak(userFeignClient.getLoginUser(request).getId()));
    }

    @GetMapping("/rank")
    public BaseResponse<List<String>> rank() {
        return ResultUtils.success(pointService.rank());
    }

    @PostMapping("/list/page")
    public BaseResponse<Page<PointRecord>> listPage(@RequestBody PageRequest query,
            HttpServletRequest request) {
        return ResultUtils.success(pointService.page(PageUtils.getPage(query), new QueryWrapper<PointRecord>()
                .eq("userId", userFeignClient.getLoginUser(request).getId()).orderByDesc("id")));
    }
}
