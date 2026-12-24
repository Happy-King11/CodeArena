package com.codearena.codearenabackendmallservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.codearena.codearenabackendmodel.model.dto.mall.OrderAddRequest;
import com.codearena.codearenabackendmodel.model.entity.MallOrder;
import java.util.List;
import java.util.Map;

public interface MallOrderService extends IService<MallOrder> {
    long exchange(OrderAddRequest request, long userId);

    boolean cancel(long orderId, long userId);

    boolean process(long orderId, String tracking);

    boolean complete(long orderId, long userId);

    List<Map<String, Object>> details(long orderId, long userId);

    Map<String, Object> adminDetail(long orderId);
}
