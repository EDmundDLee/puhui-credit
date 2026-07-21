package com.redbook.channel.infrastructure.sign;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class SignService {

    private static final Logger log = LoggerFactory.getLogger(SignService.class);

    /**
     * 对请求参数进行签名（供向银行发送请求时使用）
     */
    public String sign(Map<String, Object> params, String privateKey) {
        // TODO: 实现 RSA/SM2 签名逻辑
        // 1. 按 key 字典序排序参数
        // 2. 拼接成 query string
        // 3. 使用私钥签名
        log.info("Sign placeholder for params: {}", params.keySet());
        return "PLACEHOLDER_SIGN";
    }

    /**
     * 验证银行回调签名
     */
    public boolean verify(String body, String signature, String publicKey) {
        // TODO: 实现验签逻辑
        // 1. 使用公钥验证签名
        // 2. 返回验证结果
        log.info("Verify signature placeholder");
        return true;
    }
}
