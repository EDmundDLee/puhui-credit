package com.redbook.common.enums;

public enum TriggerSource {
    USER("USER", "用户操作"),
    CHANNEL_CALLBACK("CHANNEL_CALLBACK", "银行回调"),
    RISK("RISK", "风控结果"),
    SYSTEM("SYSTEM", "系统内部");

    private final String code;
    private final String label;

    TriggerSource(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
