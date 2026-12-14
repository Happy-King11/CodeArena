package com.codearena.codearenabackendgateway.config;

import com.alibaba.csp.sentinel.adapter.gateway.common.rule.GatewayFlowRule;
import com.alibaba.csp.sentinel.adapter.gateway.common.rule.GatewayRuleManager;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PostConstruct;
import java.util.Set;

@Configuration
public class GatewayLimitConfig {

    @Value("${codearena.mall-qps:2000}")
    private int mallQps;

    @Value("${codearena.question-qps:500}")
    private int questionQps;

    @PostConstruct
    public void load() {
        GatewayRuleManager.loadRules(Set.of(
                new GatewayFlowRule("codearena-backend-mall-service").setCount(mallQps).setIntervalSec(1),
                new GatewayFlowRule("codearena-backend-question-service").setCount(questionQps).setIntervalSec(1)));
    }
}
