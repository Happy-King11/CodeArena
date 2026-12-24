package com.codearena.codearenabackendmallservice.controller;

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
import com.codearena.codearenabackendmallservice.service.*;
import com.codearena.codearenabackendmodel.model.dto.mall.*;

@RestController
@RequestMapping("/order")
public class OrderController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private MallOrderService mallOrderService;

    @PostMapping("/add")
    public BaseResponse<Long> add(@RequestBody OrderAddRequest request,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(mallOrderService.exchange(request, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/cancel")
    public BaseResponse<Boolean> cancel(@RequestParam(value = "id", required = true) long id,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(mallOrderService.cancel(id, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/process")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> process(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "tracking", required = false) String tracking) {
        return ResultUtils.success(mallOrderService.process(id, tracking));
    }

    @PostMapping("/complete")
    public BaseResponse<Boolean> complete(@RequestParam(value = "id", required = true) long id,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(mallOrderService.complete(id, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @GetMapping("/detail")
    public BaseResponse<List<Map<String, Object>>> detail(@RequestParam(value = "id", required = true) long id,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(mallOrderService.details(id, userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/list/page")
    public BaseResponse<Page<MallOrder>> listPage(@RequestBody PageRequest query,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(mallOrderService.page(PageUtils.getPage(query), new QueryWrapper<MallOrder>()
                .eq("userId", userFeignClient.getLoginUser(httpRequest).getId()).orderByDesc("id")));
    }

    @GetMapping("/admin/detail")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Map<String, Object>> adminDetail(@RequestParam("id") long id) {
        return ResultUtils.success(mallOrderService.adminDetail(id));
    }

    @PostMapping("/admin/list")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<MallOrder>> adminList(@RequestBody PageRequest query) {
        return ResultUtils.success(mallOrderService.page(PageUtils.getPage(query), new QueryWrapper<MallOrder>().orderByDesc("id")));
    }
}
