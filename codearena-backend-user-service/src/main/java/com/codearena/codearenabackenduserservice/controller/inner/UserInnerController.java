package com.codearena.codearenabackenduserservice.controller.inner;

import com.codearena.codearenabackendmodel.model.entity.User;
import com.codearena.codearenabackendserviceclient.service.UserFeignClient;
import com.codearena.codearenabackenduserservice.service.UserService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import java.util.Collection;
import java.util.List;

/**
 * 该服务仅内部调用，不提供给前端
 */
@RestController
@RequestMapping("/inner")
public class UserInnerController implements UserFeignClient {

    @Resource
    private UserService userService;

    /**
     * 根据id获取用户
     * @param userId
     * @return
     */
    @Override
    @GetMapping("/get/id")
    public User getById(@RequestParam("userId") long userId){
        return userService.getById(userId);
    }

    /**
     * 根据id获取用户列表
     * @param idList
     * @return
     */
    @Override
    @GetMapping("/get/ids")
    public List<User> listByIds(@RequestParam("idList") Collection<Long> idList){
        return userService.listByIds(idList);
    }

    @Resource
    private com.codearena.codearenabackenduserservice.service.SocialService socialService;

    @Override
    public List<Long> fans(long id) {
        return socialService.followList(id, true);
    }

    @Override
    public boolean notifyUser(long id, String event, String message) {
        return socialService.notifyUser(id, event, message);
    }
}
