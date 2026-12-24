package com.codearena.codearenabackendmallservice.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.codearena.codearenabackendmodel.model.entity.PointRecord;

public interface PointService extends IService<PointRecord> {

    long getBalance(long userId);

    boolean sign(long userId);

    boolean reward(long submitId, Long loginUserId);

    long lockAccount(long userId);

    void changePoints(long userId, String bizType, String bizId, int amount);

    boolean featured(long postId);

    int streak(long userId);

    java.util.List<String> rank();
}
