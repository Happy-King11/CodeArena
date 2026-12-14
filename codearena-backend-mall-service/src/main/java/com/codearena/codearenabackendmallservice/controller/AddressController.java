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
@RequestMapping("/address")
public class AddressController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private ProductService productService;

    @PostMapping("/add")
    public BaseResponse<Long> add(@RequestBody AddressAddRequest request,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(productService.address(userFeignClient.getLoginUser(httpRequest).getId(), request));
    }

    @GetMapping("/list")
    public BaseResponse<List<Map<String, Object>>> list(HttpServletRequest httpRequest) {
        return ResultUtils.success(productService.addresses(userFeignClient.getLoginUser(httpRequest).getId()));
    }

    @PostMapping("/delete")
    public BaseResponse<Boolean> delete(@RequestParam(value = "id", required = true) long id,
            HttpServletRequest httpRequest) {
        return ResultUtils.success(productService.removeAddress(userFeignClient.getLoginUser(httpRequest).getId(), id));
    }
}
