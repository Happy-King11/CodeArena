package com.codearena.codearenabackendserviceclient.service;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import com.codearena.codearenabackendmodel.model.entity.ForumPost;

@FeignClient(name = "codearena-backend-forum-service", path = "/api/forum/inner")
public interface ForumFeignClient {

    @GetMapping("/featured")
    ForumPost featured(@RequestParam("id") long id);
}
