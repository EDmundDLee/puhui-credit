package com.redbook.channel.routing;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.redbook.channel.domain.ChannelConfig;
import com.redbook.channel.domain.ChannelRouteRule;
import com.redbook.channel.infrastructure.mapper.ChannelConfigMapper;
import com.redbook.channel.infrastructure.mapper.ChannelRouteRuleMapper;
import com.redbook.common.dto.RouteMatchRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class RouteMatcher {

    private static final Logger log = LoggerFactory.getLogger(RouteMatcher.class);

    private final ChannelConfigMapper configMapper;
    private final ChannelRouteRuleMapper ruleMapper;

    public RouteMatcher(ChannelConfigMapper configMapper, ChannelRouteRuleMapper ruleMapper) {
        this.configMapper = configMapper;
        this.ruleMapper = ruleMapper;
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

    private boolean matchProduct(String ruleExpr, Long productId) {
        // ruleExpr: {"productId": 123}
        try {
            String expected = ruleExpr.replaceAll(".*\"productId\"\\s*:\\s*(\\d+).*", "$1");
            return productId != null && productId.toString().equals(expected);
        } catch (Exception e) {
            return false;
        }
    }

    private boolean matchAmountRange(String ruleExpr, java.math.BigDecimal amount) {
        // ruleExpr: {"min": 1000, "max": 50000}
        try {
            String minStr = ruleExpr.replaceAll(".*\"min\"\\s*:\\s*(\\d+).*", "$1");
            String maxStr = ruleExpr.replaceAll(".*\"max\"\\s*:\\s*(\\d+).*", "$1");
            java.math.BigDecimal min = new java.math.BigDecimal(minStr);
            java.math.BigDecimal max = new java.math.BigDecimal(maxStr);
            return amount != null && amount.compareTo(min) >= 0 && amount.compareTo(max) <= 0;
        } catch (Exception e) {
            return false;
        }
    }
}
