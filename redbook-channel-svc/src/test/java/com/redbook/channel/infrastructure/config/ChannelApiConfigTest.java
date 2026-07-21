package com.redbook.channel.infrastructure.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ChannelApiConfigTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void shouldParseFullConfigJson() throws Exception {
        String json = """
            {
              "apiBaseUrl": "https://boc.example.com",
              "appId": "redbook-app",
              "merchantNo": "M123",
              "signType": "RSA",
              "publicKey": "pub-key",
              "privateKey": "priv-key",
              "actions": {
                "CREDIT": {
                  "path": "/h5/credit/apply",
                  "method": "GET",
                  "paramMapping": {"productId": "prodId"}
                },
                "ACCOUNT": {
                  "path": "/h5/account/open",
                  "method": "GET",
                  "paramMapping": {}
                }
              },
              "callback": {
                "signHeaderName": "X-BOC-Sign",
                "responseFields": {
                  "outOrderNo": "orderNo",
                  "resultCode": "result"
                }
              }
            }
            """;

        ChannelApiConfig config = mapper.readValue(json, ChannelApiConfig.class);

        assertEquals("https://boc.example.com", config.getApiBaseUrl());
        assertEquals("RSA", config.getSignType());
        assertEquals("pub-key", config.getPublicKey());
        assertEquals("priv-key", config.getPrivateKey());

        assertNotNull(config.getActions());
        assertEquals(2, config.getActions().size());
        assertEquals("/h5/credit/apply", config.getActions().get("CREDIT").getPath());
        assertEquals("prodId", config.getActions().get("CREDIT").getParamMapping().get("productId"));

        assertNotNull(config.getCallback());
        assertEquals("X-BOC-Sign", config.getCallback().getSignHeaderName());
        assertEquals("orderNo", config.getCallback().getResponseFields().get("outOrderNo"));
    }

    @Test
    void shouldHaveDefaultMethodGet() throws Exception {
        String json = """
            {
              "apiBaseUrl": "https://test.com",
              "actions": {
                "TEST": {"path": "/test"}
              }
            }
            """;

        ChannelApiConfig config = mapper.readValue(json, ChannelApiConfig.class);
        assertEquals("GET", config.getActions().get("TEST").getMethod());
    }

    @Test
    void shouldHaveDefaultSignHeaderName() throws Exception {
        String json = """
            {
              "apiBaseUrl": "https://test.com",
              "callback": {}
            }
            """;

        ChannelApiConfig config = mapper.readValue(json, ChannelApiConfig.class);
        assertEquals("X-Sign", config.getCallback().getSignHeaderName());
    }
}
