package com.redbook.common.enums;

public enum DecisionType {
    WHITELIST("WHITELIST", "白名单审批"),
    RISK("RISK", "风控审批"),
    FINAL("FINAL", "终审");

    private final String code;
    private final String label;

    DecisionType(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
