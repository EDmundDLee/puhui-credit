package com.redbook.channel.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redbook.channel.infrastructure.config.ChannelApiConfig;
import com.redbook.channel.infrastructure.config.ChannelConfigService;
import com.redbook.channel.infrastructure.sign.SignService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BOCAdapterTest {

    @Mock private ChannelConfigService configService;
    @Mock private SignService signService;

    private BOCAdapter adapter;
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        adapter = new BOCAdapter(configService, signService, objectMapper);

        ChannelApiConfig config = new ChannelApiConfig();
        config.setApiBaseUrl("https://boc.example.com");
        config.setAppId("redbook-app");
        config.setSignType("RSA");
        config.setPublicKey("pub-key-data");
        config.setPrivateKey("priv-key-data");

        ChannelApiConfig.ActionConfig creditAction = new ChannelApiConfig.ActionConfig();
        creditAction.setPath("/h5/credit/apply");
        creditAction.setMethod("GET");
        creditAction.setParamMapping(Map.of("productId", "prodId", "amount", "applyAmt"));
        config.setActions(Map.of("CREDIT", creditAction,
                "ACCOUNT", action("/h5/account/open"),
                "BANKSIGN", action("/h5/contract/sign"),
                "DRAW", action("/h5/loan/drawdown"),
                "REPAY", action("/h5/loan/repay")));

        ChannelApiConfig.CallbackConfig callback = new ChannelApiConfig.CallbackConfig();
        callback.setSignHeaderName("X-Sign");
        callback.setResponseFields(Map.of("outOrderNo", "orderNo", "outOrderId", "orderId", "resultCode", "result"));
        config.setCallback(callback);

        when(configService.getByBankCode("BOC")).thenReturn(config);
        when(signService.sign(anyMap(), anyString())).thenReturn("SIGNED_DATA");
    }

    @Test
    void bankCodeShouldBeBOC() {
        assertEquals("BOC", adapter.getBankCode());
    }

    @Test
    void buildCreditRedirectUrlShouldIncludeBaseAndPathAndParams() {
        String url = adapter.buildRedirectUrl("CREDIT", 123L,
                Map.of("productId", 200L, "amount", "50000"));
        assertNotNull(url);
        assertTrue(url.contains("https://boc.example.com/h5/credit/apply"));
        assertTrue(url.contains("orderId=123"));
        assertTrue(url.contains("appId=redbook-app"));
        assertTrue(url.contains("sign=SIGNED_DATA"));
    }

    @Test
    void buildAccountUrlShouldWork() {
        String url = adapter.buildRedirectUrl("ACCOUNT", 456L, Map.of());
        assertTrue(url.contains("/h5/account/open"));
        assertTrue(url.contains("orderId=456"));
    }

    @Test
    void buildDrawUrlShouldWork() {
        String url = adapter.buildRedirectUrl("DRAW", 789L, Map.of());
        assertTrue(url.contains("/h5/loan/drawdown"));
    }

    @Test
    void buildRepayUrlShouldWork() {
        String url = adapter.buildRedirectUrl("REPAY", 999L, Map.of());
        assertTrue(url.contains("/h5/loan/repay"));
    }

    @Test
    void unknownActionShouldThrow() {
        assertThrows(IllegalArgumentException.class,
                () -> adapter.buildRedirectUrl("INVALID", 1L, Map.of()));
    }

    @Test
    void verifySignatureShouldUseConfigPublicKey() {
        when(signService.verify("body", "sign", "pub-key-data")).thenReturn(true);
        assertTrue(adapter.verifySignature("body", "sign"));
    }

    @Test
    void parseCallbackShouldExtractFieldsByMapping() {
        String body = "{\"outOrderNo\":\"RB123\",\"outOrderId\":\"1\",\"resultCode\":\"PASS\"}";
        Map<String, String> result = adapter.parseCallback(body);

        assertEquals("RB123", result.get("orderNo"));
        assertEquals("1", result.get("orderId"));
        assertEquals("PASS", result.get("result"));
    }

    private ChannelApiConfig.ActionConfig action(String path) {
        ChannelApiConfig.ActionConfig a = new ChannelApiConfig.ActionConfig();
        a.setPath(path);
        a.setMethod("GET");
        a.setParamMapping(Map.of());
        return a;
    }
}
