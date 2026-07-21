package com.redbook.common.exception;

public enum ErrorCode {
    ORDER_NOT_FOUND(10001, "订单不存在"),
    INVALID_STATUS_TRANSITION(10002, "非法的状态流转"),
    DUPLICATE_EVENT(10003, "重复事件"),
    CHANNEL_CONFIG_NOT_FOUND(20001, "渠道配置未找到"),
    ROUTE_NOT_MATCHED(20002, "渠道路由未匹配"),
    CALLBACK_SIGN_FAILED(20003, "回调签名验证失败"),
    RISK_DECISION_FAILED(30001, "风控决策失败");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) { this.code = code; this.message = message; }
    public int getCode() { return code; }
    public String getMessage() { return message; }
}
