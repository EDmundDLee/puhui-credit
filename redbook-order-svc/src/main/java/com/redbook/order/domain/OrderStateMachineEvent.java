package com.redbook.order.domain;

/**
 * 订单状态机事件 —— 驱动状态转换的唯一输入
 */
public enum OrderStateMachineEvent {

    // 用户操作
    SUBMIT_INFO,          // NEW → PENDING_INFO (人像比对+活体通过)
    INFO_COMPLETED,       // PENDING_INFO → PENDING_WHITELIST (完善资料提交)
    SIGN_COMPLETED,       // PENDING_SIGN → PENDING_RISK (签署完成)
    SIGN_REFUSED,         // PENDING_SIGN → SIGN_REJECTED (拒绝签署)

    // 风控结果
    WHITELIST_APPROVED,   // PENDING_WHITELIST → PENDING_CREDIT (白名单通过)
    WHITELIST_REJECTED,   // PENDING_WHITELIST → WHITELIST_REJECTED
    RISK_APPROVED,        // PENDING_RISK → PENDING_FINAL (风控通过)
    RISK_REJECTED,        // PENDING_RISK → SIGN_REJECTED

    // 终审结果
    FINAL_APPROVED,       // PENDING_FINAL → PENDING_BANK_SIGN (终审通过)
    FINAL_REJECTED,       // PENDING_FINAL → FINAL_REJECTED

    // 银行回调
    CREDIT_APPROVED,      // PENDING_CREDIT → PENDING_ACCOUNT (授信通过)
    CREDIT_REJECTED,      // PENDING_CREDIT → CREDIT_REJECTED
    ACCOUNT_OPENED,       // PENDING_ACCOUNT → PENDING_SIGN (开户完成)
    BANK_SIGN_COMPLETED,  // PENDING_BANK_SIGN → PENDING_PAYMENT (银行签约完成)

    // 系统内部
    FEE_PAID,             // PENDING_PAYMENT → PENDING_DISBURSE (服务费支付成功)
    DISBURSE_COMPLETED,   // PENDING_DISBURSE → DISBURSED (放款完成)
    SETTLE,               // DISBURSED → SETTLED (账单结清)
    TERMINATE             // DISBURSED → TERMINATED (提前终止)
}
