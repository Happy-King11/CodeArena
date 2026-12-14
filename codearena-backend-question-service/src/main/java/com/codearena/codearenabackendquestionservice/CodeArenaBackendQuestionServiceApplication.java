package com.codearena.codearenabackendquestionservice;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@MapperScan("com.codearena.codearenabackendquestionservice.mapper")
@EnableScheduling
@EnableAspectJAutoProxy(proxyTargetClass = true, exposeProxy = true)
@ComponentScan("com.codearena")
@EnableDiscoveryClient
@EnableFeignClients(basePackages = {"com.codearena.codearenabackendserviceclient.service"})
public class CodeArenaBackendQuestionServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodeArenaBackendQuestionServiceApplication.class, args);
    }

}
