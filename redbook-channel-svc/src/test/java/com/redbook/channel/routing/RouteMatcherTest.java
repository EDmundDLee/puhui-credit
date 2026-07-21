package com.redbook.channel.routing;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.redbook.channel.domain.ChannelConfig;
import com.redbook.channel.domain.ChannelRouteRule;
import com.redbook.channel.infrastructure.mapper.ChannelConfigMapper;
import com.redbook.channel.infrastructure.mapper.ChannelRouteRuleMapper;
import com.redbook.common.dto.RouteMatchRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RouteMatcherTest {

    @Mock private ChannelConfigMapper configMapper;
    @Mock private ChannelRouteRuleMapper ruleMapper;

    private RouteMatcher matcher;
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        matcher = new RouteMatcher(configMapper, ruleMapper, objectMapper);
    }

    @Test
    void shouldMatchProductRule() {
        ChannelRouteRule rule = new ChannelRouteRule();
        rule.setId(1L);
        rule.setChannelId(1L);
        rule.setRuleName("test-product");
        rule.setRuleType("PRODUCT");
        rule.setRuleExpr("{\"productId\": 200}");
        rule.setPriority(0);
        rule.setStatus(1);

        ChannelConfig config = new ChannelConfig();
        config.setId(1L);
        config.setBankCode("BOC");
        config.setBankName("中国银行");
        config.setStatus(1);

        when(ruleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(rule));
        when(configMapper.selectById(1L)).thenReturn(config);

        RouteMatchRequest request = new RouteMatchRequest(200L, 100L, new BigDecimal("10000"));
        ChannelConfig result = matcher.match(request);

        assertNotNull(result);
        assertEquals("BOC", result.getBankCode());
    }

    @Test
    void shouldMatchWildcardProduct() {
        ChannelRouteRule rule = new ChannelRouteRule();
        rule.setId(1L);
        rule.setChannelId(1L);
        rule.setRuleName("wildcard");
        rule.setRuleType("PRODUCT");
        rule.setRuleExpr("{\"productId\": \"*\"}");
        rule.setPriority(0);
        rule.setStatus(1);

        ChannelConfig config = new ChannelConfig();
        config.setId(1L);
        config.setBankCode("BOC");
        config.setBankName("中国银行");
        config.setStatus(1);

        when(ruleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(rule));
        when(configMapper.selectById(1L)).thenReturn(config);

        ChannelConfig result = matcher.match(new RouteMatchRequest(999L, 100L, null));
        assertNotNull(result);
        assertEquals("BOC", result.getBankCode());
    }

    @Test
    void shouldMatchAmountRange() {
        ChannelRouteRule rule = new ChannelRouteRule();
        rule.setId(1L);
        rule.setChannelId(1L);
        rule.setRuleName("amount-range");
        rule.setRuleType("AMOUNT_RANGE");
        rule.setRuleExpr("{\"min\": 1000, \"max\": 50000}");
        rule.setPriority(0);
        rule.setStatus(1);

        ChannelConfig config = new ChannelConfig();
        config.setId(1L);
        config.setBankCode("BOC");
        config.setBankName("中国银行");
        config.setStatus(1);

        when(ruleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(rule));
        when(configMapper.selectById(1L)).thenReturn(config);

        ChannelConfig result = matcher.match(new RouteMatchRequest(null, 100L, new BigDecimal("30000")));
        assertNotNull(result);
    }

    @Test
    void amountOutOfRangeShouldNotMatch() {
        ChannelRouteRule rule = new ChannelRouteRule();
        rule.setId(1L);
        rule.setChannelId(1L);
        rule.setRuleName("amount-range");
        rule.setRuleType("AMOUNT_RANGE");
        rule.setRuleExpr("{\"min\": 1000, \"max\": 50000}");
        rule.setPriority(0);
        rule.setStatus(1);

        when(ruleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(rule));

        ChannelConfig result = matcher.match(new RouteMatchRequest(null, 100L, new BigDecimal("100000")));
        assertNull(result);
    }

    @Test
    void productMismatchShouldNotMatch() {
        ChannelRouteRule rule = new ChannelRouteRule();
        rule.setId(1L);
        rule.setChannelId(1L);
        rule.setRuleName("test-product");
        rule.setRuleType("PRODUCT");
        rule.setRuleExpr("{\"productId\": 200}");
        rule.setPriority(0);
        rule.setStatus(1);

        when(ruleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(rule));

        ChannelConfig result = matcher.match(new RouteMatchRequest(999L, 100L, null));
        assertNull(result);
    }

    @Test
    void disabledRuleShouldBeSkipped() {
        ChannelRouteRule rule = new ChannelRouteRule();
        rule.setId(1L);
        rule.setChannelId(1L);
        rule.setRuleName("disabled-rule");
        rule.setRuleType("PRODUCT");
        rule.setRuleExpr("{\"productId\": 200}");
        rule.setPriority(0);
        rule.setStatus(0); // disabled

        when(ruleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());

        ChannelConfig result = matcher.match(new RouteMatchRequest(200L, 100L, null));
        assertNull(result);
    }

    @Test
    void higherPriorityRuleShouldMatchFirst() {
        ChannelRouteRule lowPrio = new ChannelRouteRule();
        lowPrio.setId(1L); lowPrio.setChannelId(1L);
        lowPrio.setRuleName("low"); lowPrio.setRuleType("PRODUCT");
        lowPrio.setRuleExpr("{\"productId\": \"*\"}");
        lowPrio.setPriority(10); lowPrio.setStatus(1);

        ChannelRouteRule highPrio = new ChannelRouteRule();
        highPrio.setId(2L); highPrio.setChannelId(2L);
        highPrio.setRuleName("high"); highPrio.setRuleType("PRODUCT");
        highPrio.setRuleExpr("{\"productId\": 200}");
        highPrio.setPriority(0); highPrio.setStatus(1);

        ChannelConfig config1 = new ChannelConfig();
        config1.setId(1L); config1.setBankCode("BOC"); config1.setStatus(1);
        ChannelConfig config2 = new ChannelConfig();
        config2.setId(2L); config2.setBankCode("ABC"); config2.setStatus(1);

        when(ruleMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(highPrio, lowPrio));
        when(configMapper.selectById(2L)).thenReturn(config2);

        ChannelConfig result = matcher.match(new RouteMatchRequest(200L, 100L, null));
        assertNotNull(result);
        assertEquals("ABC", result.getBankCode()); // high priority wins
    }
}
