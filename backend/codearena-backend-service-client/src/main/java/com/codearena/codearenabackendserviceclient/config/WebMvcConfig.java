package com.codearena.codearenabackendserviceclient.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.codearena.codearenabackendcommon.annotation.AuthCheck;
import com.codearena.codearenabackendcommon.common.ErrorCode;
import com.codearena.codearenabackendcommon.exception.ThrowUtils;
import com.codearena.codearenabackendmodel.model.entity.User;
import com.codearena.codearenabackendserviceclient.service.UserFeignClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 各业务服务共用的分页和角色校验。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @org.springframework.context.annotation.Lazy
    @Resource
    private UserFeignClient userFeignClient;

    @Resource
    private org.springframework.data.redis.core.StringRedisTemplate redis;

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor());
        return interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                if (handler instanceof HandlerMethod) {
                    javax.servlet.http.HttpSession session = request.getSession(false);
                    String day = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Shanghai")).toString();
                    if (session != null && !day.equals(session.getAttribute("codearena:uv"))) {
                        Object user = session.getAttribute(com.codearena.codearenabackendcommon.constant.UserConstant.USER_LOGIN_STATE);
                        if (user instanceof User) {
                            redis.opsForHyperLogLog().add("codearena:uv:" + day, ((User) user).getId().toString());
                            session.setAttribute("codearena:uv", day);
                        }
                    }
                    AuthCheck auth = ((HandlerMethod) handler).getMethodAnnotation(AuthCheck.class);
                    if (auth != null) {
                        User user = userFeignClient.getLoginUser(request);
                        ThrowUtils.throwIf(!auth.mustRole().isEmpty() && !auth.mustRole().equals(user.getUserRole()),
                                ErrorCode.NO_AUTH_ERROR);
                    }
                }
                return true;
            }
        });
    }
}
