package com.redbook.order.domain;

/**
 * 订单状态机事件 —— 驱动状态转换的唯一输入
 *
 * 正向流程 : 前进到下一个状态
 * 退回流程 : 审批人驳回到前置环节
 * 复议流程 : 拒绝后重新提交
 * 撤销流程 : 用户主动取消
 */
public enum OrderStateMachineEvent {

    // ======================== 正向 ========================
    SUBMIT_INFO,          // NEW → PENDING_INFO
    INFO_COMPLETED,       // PENDING_INFO → PENDING_WHITELIST
    SIGN_COMPLETED,       // PENDING_SIGN → PENDING_RISK
    SIGN_REFUSED,         // PENDING_SIGN → SIGN_REJECTED

    WHITELIST_APPROVED,   // PENDING_WHITELIST → PENDING_CREDIT
    WHITELIST_REJECTED,   // PENDING_WHITELIST → WHITELIST_REJECTED
    RISK_APPROVED,        // PENDING_RISK → PENDING_FINAL
    RISK_REJECTED,        // PENDING_RISK → SIGN_REJECTED

    FINAL_APPROVED,       // PENDING_FINAL → PENDING_BANK_SIGN
    FINAL_REJECTED,       // PENDING_FINAL → FINAL_REJECTED

    CREDIT_APPROVED,      // PENDING_CREDIT → PENDING_ACCOUNT
    CREDIT_REJECTED,      // PENDING_CREDIT → CREDIT_REJECTED
    ACCOUNT_OPENED,       // PENDING_ACCOUNT → PENDING_SIGN
    BANK_SIGN_COMPLETED,  // PENDING_BANK_SIGN → PENDING_PAYMENT

    FEE_PAID,             // PENDING_PAYMENT → PENDING_DISBURSE
    DISBURSE_COMPLETED,   // PENDING_DISBURSE → DISBURSED
    SETTLE,               // DISBURSED → SETTLED
    TERMINATE,            // DISBURSED → TERMINATED

    // ======================== 退回（审批驳回） ========================
    INFO_REJECTED,        // PENDING_INFO → NEW (资料驳回)
    WHITELIST_RETURN,     // PENDING_WHITELIST → PENDING_INFO (退回补资料)
    SIGN_RETURN,          // PENDING_SIGN → PENDING_INFO (签约退回)
    RISK_RETURN,          // PENDING_RISK → PENDING_SIGN (风控退回)
    FINAL_RETURN,         // PENDING_FINAL → PENDING_RISK (终审退回)
    BANK_SIGN_RETURN,     // PENDING_BANK_SIGN → PENDING_SIGN (银行签约退回)

    // ======================== 复议（拒绝→重新提交） ========================
    WHITELIST_RESUBMIT,   // WHITELIST_REJECTED → PENDING_WHITELIST
    CREDIT_RESUBMIT,      // CREDIT_REJECTED → PENDING_CREDIT
    SIGN_RESUBMIT,        // SIGN_REJECTED → PENDING_SIGN
    FINAL_RESUBMIT,       // FINAL_REJECTED → PENDING_RISK

    // ======================== 撤销 ========================
    USER_CANCEL           // 任意可取消状态 → CANCELLED
}
