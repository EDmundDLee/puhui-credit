package com.redbook.channel.adapter;

import com.redbook.channel.domain.ChannelAdapter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class BOCAdapter implements ChannelAdapter {

    private static final Logger log = LoggerFactory.getLogger(BOCAdapter.class);

    // 注入配置中心或数据库中的中国银行配置
    private String baseUrl = "https://boc.example.com/h5"; // TODO: 从 channel_config 读取

    @Override
    public String getBankCode() {
        return "BOC";
    }

    @Override
    public String buildRedirectUrl(String action, Long orderId, Map<String, Object> params) {
        // 根据中国银行 H5 接入文档组装跳转 URL
        String path = switch (action.toUpperCase()) {
            case "CREDIT"   -> "/credit/apply";
            case "ACCOUNT"  -> "/account/open";
            case "BANKSIGN" -> "/contract/sign";
            case "DRAW"     -> "/loan/drawdown";
            case "REPAY"    -> "/loan/repay";
            default -> throw new IllegalArgumentException("Unknown action: " + action);
        };

        StringBuilder url = new StringBuilder(baseUrl + path + "?orderId=" + orderId);
        params.forEach((k, v) -> url.append("&").append(k).append("=").append(v));

        log.info("BOC redirect URL built: action={}, orderId={}", action, orderId);
        return url.toString();
    }

    @Override
    public boolean verifySignature(String body, String sign) {
        // TODO: 实现中国银行 RSA/SM2 签名验证
        // 1. 从 channel_config 获取中国银行公钥
        // 2. 对 body 进行验签
        log.info("BOC signature verification placeholder");
        return true;
    }

    @Override
    public Map<String, String> parseCallback(String body) {
        // TODO: 根据中国银行回调报文格式解析
        // 实际需要：JSON/XML 解析 → 提取 orderNo, result, creditNo 等字段
        log.info("BOC callback parsing placeholder: {}", body);
        return Map.of("result", "PASS", "orderNo", "parsed-from-body");
    }
}
