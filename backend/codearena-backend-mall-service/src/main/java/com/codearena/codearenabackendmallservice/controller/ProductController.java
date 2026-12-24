package com.codearena.codearenabackendmallservice.controller;

import com.codearena.codearenabackendcommon.common.*;
import com.codearena.codearenabackendcommon.annotation.AuthCheck;
import com.codearena.codearenabackendcommon.exception.*;
import com.codearena.codearenabackendcommon.constant.UserConstant;
import com.codearena.codearenabackendmodel.model.entity.*;
import com.codearena.codearenabackendmodel.model.vo.*;
import com.codearena.codearenabackendserviceclient.service.*;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;
import java.time.*;
import java.util.*;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmallservice.service.*;
import com.codearena.codearenabackendmodel.model.dto.mall.*;

@RestController
@RequestMapping("/product")
public class ProductController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private ProductService productService;

    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> add(@RequestBody ProductAddRequest request) {
        return ResultUtils.success(productService.add(request));
    }

    @PostMapping("/update")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Boolean> update(@RequestParam(value = "id", required = true) long id,
            @RequestParam(value = "onSale", required = true) boolean onSale,
            @RequestParam(value = "restock", required = true) int restock) {
        return ResultUtils.success(productService.change(id, onSale, restock));
    }

    @GetMapping("/get")
    public BaseResponse<MallProduct> get(@RequestParam(value = "id", required = true) long id) {
        return ResultUtils.success(productService.detail(id));
    }

    @PostMapping("/admin/list")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Page<MallProduct>> adminList(@RequestBody ProductQueryRequest query) {
        return ResultUtils.success(productService.search(query, query.getOnSale()));
    }

    @PostMapping("/list/page")
    public BaseResponse<Page<MallProduct>> listPage(@RequestBody ProductQueryRequest query) {
        return ResultUtils.success(productService.search(query));
    }
}
