package com.codearena.codearenabackendmallservice.controller;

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
import com.codearena.codearenabackendmodel.model.dto.mall.SeckillAddRequest;
import com.codearena.codearenabackendmallservice.service.SeckillService;

@RestController
@RequestMapping("/seckill")
public class SeckillController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private SeckillService seckillService;

    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> add(@RequestBody SeckillAddRequest data) {
        return ResultUtils.success(seckillService.create(data));
    }

    @PostMapping("/warm")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> warm(@RequestParam(value = "id", required = true) long id) {
        return ResultUtils.success(seckillService.warm(id));
    }

    @GetMapping("/list")
    public BaseResponse<List<Map<String, Object>>> list() {
        return ResultUtils.success(seckillService.activities());
    }

    @PostMapping("/do")
    public BaseResponse<String> reserve(@RequestParam(value = "activityId", required = true) long activityId,
            @RequestParam(value = "addressId", required = false) Long addressId,
            HttpServletRequest request) {
        return ResultUtils.success(seckillService.reserve(activityId, userFeignClient.getLoginUser(request).getId(), addressId));
    }

    @GetMapping("/result")
    public BaseResponse<Map<String, Object>> result(@RequestParam(value = "activityId", required = true) long activityId,
            @RequestParam(value = "id", required = true) long id,
            HttpServletRequest request) {
        return ResultUtils.success(seckillService.result(activityId, id, userFeignClient.getLoginUser(request).getId()));
    }
}
