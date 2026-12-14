package com.codearena.codearenabackendmallservice.controller;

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
import com.codearena.codearenabackendmallservice.service.*;
import com.codearena.codearenabackendmodel.model.dto.mall.*;

@RestController
@RequestMapping("/cart")
public class CartController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private ProductService productService;

    @PostMapping("/update")
    public BaseResponse<Boolean> update(@RequestParam(value = "productId", required = true) long productId,
            @RequestParam(value = "quantity", required = true) int quantity,
            HttpServletRequest request) {
        return ResultUtils.success(productService.cart(userFeignClient.getLoginUser(request).getId(), productId, quantity));
    }

    @GetMapping("/list")
    public BaseResponse<List<Map<String, Object>>> list(HttpServletRequest request) {
        return ResultUtils.success(productService.carts(userFeignClient.getLoginUser(request).getId()));
    }

    @PostMapping("/clear")
    public BaseResponse<Boolean> clear(HttpServletRequest request) {
        return ResultUtils.success(productService.clear(userFeignClient.getLoginUser(request).getId()));
    }
}
