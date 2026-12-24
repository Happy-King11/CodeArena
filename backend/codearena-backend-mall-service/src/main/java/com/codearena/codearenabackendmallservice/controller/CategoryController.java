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
import java.time.*;
import java.util.*;
import static com.codearena.codearenabackendcommon.common.ErrorCode.*;
import com.codearena.codearenabackendmallservice.service.*;
import com.codearena.codearenabackendmodel.model.dto.mall.*;

@RestController
@RequestMapping("/category")
public class CategoryController {

    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private ProductService productService;

    @PostMapping("/add")
    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    public BaseResponse<Long> add(@RequestParam(value = "name", required = false) String name) {
        return ResultUtils.success(productService.category(name));
    }

    @GetMapping("/list")
    public BaseResponse<List<Map<String, Object>>> list() {
        return ResultUtils.success(productService.categories());
    }
}
