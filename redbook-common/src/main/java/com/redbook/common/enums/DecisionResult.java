package com.redbook.common.enums;

public enum DecisionResult {
    PASS("PASS", "通过"),
    REJECT("REJECT", "拒绝");

    private final String code;
    private final String label;

    DecisionResult(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
