package com.redbook.channel.infrastructure.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

/**
 * t_channel_config.config_json 的解析结构。
 * 每个银行渠道的所有 API 参数都从该 JSON 中加载，零硬编码。
 */
public class ChannelApiConfig {

    /** 银行 H5 基地址 */
    private String apiBaseUrl;

    /** 应用标识（银行分配） */
    private String appId;

    /** 商户号 */
    private String merchantNo;

    /** 签名算法：RSA / SM2 */
    private String signType;

    /** 银行公钥（验回调签名用） */
    private String publicKey;

    /** 我方私钥（请求签名用） */
    private String privateKey;

    /** 回调配置 */
    private CallbackConfig callback;

    /** 每个 action 的 URL 和参数映射 */
    private Map<String, ActionConfig> actions;

    // ---- getters / setters ----

    public String getApiBaseUrl() { return apiBaseUrl; }
    public void setApiBaseUrl(String apiBaseUrl) { this.apiBaseUrl = apiBaseUrl; }
    public String getAppId() { return appId; }
    public void setAppId(String appId) { this.appId = appId; }
    public String getMerchantNo() { return merchantNo; }
    public void setMerchantNo(String merchantNo) { this.merchantNo = merchantNo; }
    public String getSignType() { return signType; }
    public void setSignType(String signType) { this.signType = signType; }
    public String getPublicKey() { return publicKey; }
    public void setPublicKey(String publicKey) { this.publicKey = publicKey; }
    public String getPrivateKey() { return privateKey; }
    public void setPrivateKey(String privateKey) { this.privateKey = privateKey; }
    public CallbackConfig getCallback() { return callback; }
    public void setCallback(CallbackConfig callback) { this.callback = callback; }
    public Map<String, ActionConfig> getActions() { return actions; }
    public void setActions(Map<String, ActionConfig> actions) { this.actions = actions; }

    // ---- 内嵌类 ----

    public static class ActionConfig {
        /** H5 页面路径，如 /h5/credit/apply */
        private String path;
        /** HTTP 方法 */
        private String method = "GET";
        /** 参数映射：我方参数名 → 银行参数名 */
        private Map<String, String> paramMapping;

        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
        public String getMethod() { return method; }
        public void setMethod(String method) { this.method = method; }
        public Map<String, String> getParamMapping() { return paramMapping; }
        public void setParamMapping(Map<String, String> paramMapping) { this.paramMapping = paramMapping; }
    }

    public static class CallbackConfig {
        /** 签名字段在请求头中的名称 */
        private String signHeaderName = "X-Sign";
        /** 回调报文字段映射：银行字段 → 我方字段 */
        private Map<String, String> responseFields;

        public String getSignHeaderName() { return signHeaderName; }
        public void setSignHeaderName(String signHeaderName) { this.signHeaderName = signHeaderName; }
        public Map<String, String> getResponseFields() { return responseFields; }
        public void setResponseFields(Map<String, String> responseFields) { this.responseFields = responseFields; }
    }
}
