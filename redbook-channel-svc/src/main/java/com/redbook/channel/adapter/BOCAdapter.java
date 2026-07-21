package com.redbook.channel.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.redbook.channel.domain.ChannelAdapter;
import com.redbook.channel.infrastructure.config.ChannelApiConfig;
import com.redbook.channel.infrastructure.config.ChannelConfigService;
import com.redbook.channel.infrastructure.sign.SignService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

@Component
public class BOCAdapter implements ChannelAdapter {

    private static final Logger log = LoggerFactory.getLogger(BOCAdapter.class);
    private static final String BANK_CODE = "BOC";

    private final ChannelConfigService configService;
    private final SignService signService;
    private final ObjectMapper objectMapper;

    public BOCAdapter(ChannelConfigService configService, SignService signService, ObjectMapper objectMapper) {
        this.configService = configService;
        this.signService = signService;
        this.objectMapper = objectMapper;
    }

    @Override
    public String getBankCode() {
        return BANK_CODE;
    }

    // ---- H5 URL 构建：100% 数据库驱动 ----

    @Override
    public String buildRedirectUrl(String action, Long orderId, Map<String, Object> params) {
        ChannelApiConfig config = configService.getByBankCode(BANK_CODE);
        ChannelApiConfig.ActionConfig actionConfig = config.getActions().get(action.toUpperCase());

        if (actionConfig == null) {
            throw new IllegalArgumentException("No config for action: " + action + " in bank: " + BANK_CODE);
        }

        // 1. 拼接 base + path
        StringBuilder url = new StringBuilder(config.getApiBaseUrl() + actionConfig.getPath());

        // 2. 按 paramMapping 映射参数
        Map<String, Object> mappedParams = mapParams(actionConfig, orderId, params);
        mappedParams.put("appId", config.getAppId());

        // 3. 签名
        String sign = signService.sign(mappedParams, config.getPrivateKey());
        mappedParams.put("sign", sign);

        // 4. 拼接 query string
        boolean first = true;
        for (Map.Entry<String, Object> e : mappedParams.entrySet()) {
            url.append(first ? "?" : "&");
            url.append(e.getKey()).append("=").append(e.getValue());
            first = false;
        }

        log.info("BOC H5 URL built: action={}, orderId={}, url={}", action, orderId, url);
        return url.toString();
    }

    // ---- 回调验签：从 DB 读取公钥 ----

    @Override
    public boolean verifySignature(String body, String sign) {
        ChannelApiConfig config = configService.getByBankCode(BANK_CODE);
        return signService.verify(body, sign, config.getPublicKey());
    }

    // ---- 回调解析：按字段映射提取 ----

    @Override
    public Map<String, String> parseCallback(String body) {
        ChannelApiConfig config = configService.getByBankCode(BANK_CODE);
        Map<String, String> result = new HashMap<>();

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> bodyMap = objectMapper.readValue(body, Map.class);

            // 按 responseFields 映射提取：银行字段名 → 我方标准字段名
            Map<String, String> fieldMapping = config.getCallback().getResponseFields();
            if (fieldMapping != null) {
                for (Map.Entry<String, String> entry : fieldMapping.entrySet()) {
                    String bankField = entry.getKey();    // e.g. "outOrderNo"
                    String ourField = entry.getValue();    // e.g. "orderNo"
                    Object value = bodyMap.get(bankField);
                    if (value != null) {
                        result.put(ourField, value.toString());
                    }
                }
            }

            log.info("BOC callback parsed: fields={}", result.keySet());
        } catch (Exception e) {
            log.error("Failed to parse BOC callback body: {}", body, e);
        }

        return result;
    }

    // ---- private helpers ----

    private Map<String, Object> mapParams(ChannelApiConfig.ActionConfig actionConfig,
                                           Long orderId, Map<String, Object> inputParams) {
        Map<String, Object> mapped = new HashMap<>();
        mapped.put("orderId", orderId);

        Map<String, String> mapping = actionConfig.getParamMapping();
        if (mapping != null) {
            for (Map.Entry<String, String> entry : mapping.entrySet()) {
                String ourKey = entry.getKey();     // e.g. "productId"
                String bankKey = entry.getValue();   // e.g. "prodId"
                Object value = inputParams.get(ourKey);
                if (value != null) {
                    mapped.put(bankKey, value);
                }
            }
        }

        return mapped;
    }
}
