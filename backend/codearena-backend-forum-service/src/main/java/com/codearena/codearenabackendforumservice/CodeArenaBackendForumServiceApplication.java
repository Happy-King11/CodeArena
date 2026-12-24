package com.codearena.codearenabackendforumservice;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;

@SpringBootApplication(scanBasePackages = "com.codearena")
@MapperScan("com.codearena.codearenabackendforumservice.mapper")
@org.springframework.scheduling.annotation.EnableScheduling
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.codearena.codearenabackendserviceclient.service")
public class CodeArenaBackendForumServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodeArenaBackendForumServiceApplication.class, args);
    }
}
