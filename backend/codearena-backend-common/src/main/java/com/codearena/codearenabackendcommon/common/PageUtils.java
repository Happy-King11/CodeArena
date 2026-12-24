package com.codearena.codearenabackendcommon.common;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codearena.codearenabackendcommon.exception.ThrowUtils;

public class PageUtils {

    public static <T> Page<T> getPage(PageRequest request) {
        ThrowUtils.throwIf(request == null || request.getCurrent() < 1 || request.getCurrent() > Integer.MAX_VALUE
                || request.getPageSize() < 1 || request.getPageSize() > 20, ErrorCode.PARAMS_ERROR);
        return new Page<>(request.getCurrent(), request.getPageSize());
    }
}
