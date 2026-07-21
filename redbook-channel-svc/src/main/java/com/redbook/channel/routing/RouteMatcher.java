package com.redbook.channel.routing;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.redbook.channel.domain.ChannelConfig;
import com.redbook.channel.domain.ChannelRouteRule;
import com.redbook.channel.infrastructure.mapper.ChannelConfigMapper;
import com.redbook.channel.infrastructure.mapper.ChannelRouteRuleMapper;
import com.redbook.common.dto.RouteMatchRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Component
public class RouteMatcher {

    private static final Logger log = LoggerFactory.getLogger(RouteMatcher.class);

    private final ChannelConfigMapper configMapper;
    private final ChannelRouteRuleMapper ruleMapper;
    private final ObjectMapper objectMapper;

    public RouteMatcher(ChannelConfigMapper configMapper, ChannelRouteRuleMapper ruleMapper,
                         ObjectMapper objectMapper) {
        this.configMapper = configMapper;
        this.ruleMapper = ruleMapper;
        this.objectMapper = objectMapper;
    }

    /**
     * 根据上下文匹配渠道，返回优先级最高的匹配结果
     */
    public ChannelConfig match(RouteMatchRequest request) {
        // 查询所有启用的路由规则，按优先级排序
        List<ChannelRouteRule> rules = ruleMapper.selectList(
                new LambdaQueryWrapper<ChannelRouteRule>()
                        .eq(ChannelRouteRule::getStatus, 1)
                        .orderByAsc(ChannelRouteRule::getPriority)
        );

        for (ChannelRouteRule rule : rules) {
            if (matchRule(rule, request)) {
                ChannelConfig config = configMapper.selectById(rule.getChannelId());
                if (config != null && config.getStatus() == 1) {
                    log.info("Route matched: channelId={}, bankCode={}, rule={}",
                            config.getId(), config.getBankCode(), rule.getRuleName());
                    return config;
                }
            }
        }

        log.warn("No route matched for request: productId={}, userId={}",
                request.getProductId(), request.getUserId());
        return null;
    }

    private boolean matchRule(ChannelRouteRule rule, RouteMatchRequest request) {
        return switch (rule.getRuleType().toUpperCase()) {
            case "PRODUCT" -> matchProduct(rule.getRuleExpr(), request.getProductId());
            case "AMOUNT_RANGE" -> matchAmountRange(rule.getRuleExpr(), request.getAmount());
            case "REGION", "USER_TAG" -> true; // TODO: 扩展更多路由维度
            default -> false;
        };
    }

    @SuppressWarnings("unchecked")
    private boolean matchProduct(String ruleExpr, Long productId) {
        try {
            Map<String, Object> rule = objectMapper.readValue(ruleExpr, Map.class);
            Object expected = rule.get("productId");
            if (expected == null) return false;
            if ("*".equals(expected.toString())) return true;
            return productId != null && productId.toString().equals(expected.toString());
        } catch (Exception e) {
            log.warn("Failed to parse product rule: {}", ruleExpr, e);
            return false;
        }
    }

    private boolean matchAmountRange(String ruleExpr, BigDecimal amount) {
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> rule = objectMapper.readValue(ruleExpr, Map.class);
            Object minObj = rule.get("min");
            Object maxObj = rule.get("max");
            if (minObj == null || maxObj == null || amount == null) return false;
            BigDecimal min = new BigDecimal(minObj.toString());
            BigDecimal max = new BigDecimal(maxObj.toString());
            return amount.compareTo(min) >= 0 && amount.compareTo(max) <= 0;
        } catch (Exception e) {
            log.warn("Failed to parse amount range rule: {}", ruleExpr, e);
            return false;
        }
    }
}
