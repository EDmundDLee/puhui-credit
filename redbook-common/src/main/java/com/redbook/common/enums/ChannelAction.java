package com.redbook.common.enums;

public enum ChannelAction {
    CREDIT("CREDIT", "申请授信"),
    ACCOUNT("ACCOUNT", "开户"),
    BANKSIGN("BANKSIGN", "签约银行合同"),
    DRAW("DRAW", "支用"),
    REPAY("REPAY", "还款");

    private final String code;
    private final String label;

    ChannelAction(String code, String label) { this.code = code; this.label = label; }
    public String getCode() { return code; }
    public String getLabel() { return label; }
}
