package com.codearena.codearenabackendmallservice.controller.inner;

import com.codearena.codearenabackendmallservice.service.PointService;
import com.codearena.codearenabackendserviceclient.service.MallFeignClient;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

@RestController
@RequestMapping("/inner")
public class MallInnerController implements MallFeignClient {

    @Resource
    private PointService pointService;

    @Override
    public boolean reward(long submitId) {
        return pointService.reward(submitId, null);
    }

    @Override
    public boolean featured(long postId) {
        return pointService.featured(postId);
    }

    @Override
    public int streak(long userId) {
        return pointService.streak(userId);
    }
}
