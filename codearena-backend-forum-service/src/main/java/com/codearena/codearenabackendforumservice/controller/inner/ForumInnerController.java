package com.codearena.codearenabackendforumservice.controller.inner;

import com.codearena.codearenabackendmodel.model.dto.forum.*;
import com.codearena.codearenabackendforumservice.service.ForumService;
import com.codearena.codearenabackendmodel.model.entity.ForumPost;
import com.codearena.codearenabackendserviceclient.service.ForumFeignClient;
import org.springframework.web.bind.annotation.*;
import javax.annotation.Resource;

@RestController
@RequestMapping("/inner")
public class ForumInnerController implements ForumFeignClient {
    @Resource
    private ForumService forumService;

    @Override
    public ForumPost featured(long id) {
        return forumService.detail(id);
    }
}
