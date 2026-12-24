package com.codearena.codearenabackendserviceclient.service;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "codearena-backend-mall-service", path = "/api/mall/inner")
public interface MallFeignClient {

    @PostMapping("/reward")
    boolean reward(@RequestParam("submitId") long submitId);

    @PostMapping("/featured")
    boolean featured(@RequestParam("postId") long postId);

    @org.springframework.web.bind.annotation.GetMapping("/streak")
    int streak(@RequestParam("userId") long userId);
}
