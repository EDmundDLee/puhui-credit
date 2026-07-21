package com.redbook.common.enums;

public enum OrderStatus {

    // 主状态（正向流程）
    NEW("NEW", "新申请"),
    PENDING_INFO("PENDING_INFO", "待完善资料"),
    PENDING_WHITELIST("PENDING_WHITELIST", "白名单审批中"),
    PENDING_CREDIT("PENDING_CREDIT", "待银行授信"),
    PENDING_ACCOUNT("PENDING_ACCOUNT", "待开户"),
    PENDING_SIGN("PENDING_SIGN", "待签约"),
    PENDING_RISK("PENDING_RISK", "风控审批中"),
    PENDING_FINAL("PENDING_FINAL", "待终审"),
    PENDING_BANK_SIGN("PENDING_BANK_SIGN", "待签约银行合同"),
    PENDING_PAYMENT("PENDING_PAYMENT", "待支付服务费"),
    PENDING_DISBURSE("PENDING_DISBURSE", "待放款"),
    DISBURSED("DISBURSED", "已放款"),

    // 终态
    WHITELIST_REJECTED("WHITELIST_REJECTED", "银行白名单拒绝"),
    CREDIT_REJECTED("CREDIT_REJECTED", "授信拒绝"),
    SIGN_REJECTED("SIGN_REJECTED", "拒绝签署合同"),
    FINAL_REJECTED("FINAL_REJECTED", "终审拒绝"),
    TERMINATED("TERMINATED", "提前终止授信"),
    SETTLED("SETTLED", "账单已结清"),
    CANCELLED("CANCELLED", "用户取消");

    private final String code;
    private final String label;

    OrderStatus(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() { return code; }
    public String getLabel() { return label; }

    public boolean isTerminal() {
        return this == WHITELIST_REJECTED
            || this == CREDIT_REJECTED
            || this == SIGN_REJECTED
            || this == FINAL_REJECTED
            || this == TERMINATED
            || this == SETTLED
            || this == CANCELLED;
    }

    /** 是否允许用户主动取消（放款前的非终态） */
    public boolean isCancellable() {
        return !isTerminal() && this != DISBURSED;
    }
}
