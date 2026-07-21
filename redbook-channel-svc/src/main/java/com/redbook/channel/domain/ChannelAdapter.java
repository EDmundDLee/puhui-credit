package com.redbook.channel.domain;

import java.util.Map;

public interface ChannelAdapter {

    String getBankCode();

    /**
     * 构建银行 H5 跳转 URL
     * @param action 动作: CREDIT / ACCOUNT / BANKSIGN / DRAW / REPAY
     * @param orderId 订单ID
     * @param params 业务参数
     * @return 银行 H5 跳转 URL
     */
    String buildRedirectUrl(String action, Long orderId, Map<String, Object> params);

    /**
     * 验证银行回调签名
     * @param body 回调报文体
     * @param sign 签名字符串
     * @return true=验签通过
     */
    boolean verifySignature(String body, String sign);

    /**
     * 解析回调业务数据
     * @param body 回调报文体
     * @return 解析后的结果 Map
     */
    Map<String, String> parseCallback(String body);
}
