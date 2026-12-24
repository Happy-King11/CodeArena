package com.codearena.codearenabackendgateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
@EnableDiscoveryClient
public class CodeArenaBackendGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(CodeArenaBackendGatewayApplication.class, args);
    }


    /** 网关的 WebSocket 升级策略依赖 Reactor Netty，避免父 POM 引入的 Tomcat 抢先注册。 */
    @org.springframework.context.annotation.Bean
    public org.springframework.boot.web.embedded.netty.NettyReactiveWebServerFactory reactiveWebServerFactory() {
        org.springframework.boot.web.embedded.netty.NettyReactiveWebServerFactory factory =
                new org.springframework.boot.web.embedded.netty.NettyReactiveWebServerFactory();
        factory.addServerCustomizers(server -> server.option(io.netty.channel.ChannelOption.SO_BACKLOG, 2048));
        return factory;
    }
}
