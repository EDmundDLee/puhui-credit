package com.redbook.order.domain;

import com.redbook.common.enums.OrderStatus;
import com.redbook.common.enums.TriggerSource;
import com.redbook.common.exception.BizException;
import com.redbook.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

@Component
public class OrderStateMachine {

    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED_TRANSITIONS = Map.ofEntries(
        // 正向流程
        entry(OrderStatus.NEW,             Set.of(OrderStatus.PENDING_INFO)),
        entry(OrderStatus.PENDING_INFO,    Set.of(OrderStatus.PENDING_WHITELIST)),
        entry(OrderStatus.PENDING_WHITELIST, Set.of(OrderStatus.PENDING_CREDIT, OrderStatus.WHITELIST_REJECTED)),
        entry(OrderStatus.PENDING_CREDIT,  Set.of(OrderStatus.PENDING_ACCOUNT, OrderStatus.CREDIT_REJECTED)),
        entry(OrderStatus.PENDING_ACCOUNT, Set.of(OrderStatus.PENDING_SIGN)),
        entry(OrderStatus.PENDING_SIGN,    Set.of(OrderStatus.PENDING_RISK, OrderStatus.SIGN_REJECTED)),
        entry(OrderStatus.PENDING_RISK,    Set.of(OrderStatus.PENDING_FINAL, OrderStatus.SIGN_REJECTED)),
        entry(OrderStatus.PENDING_FINAL,   Set.of(OrderStatus.PENDING_BANK_SIGN, OrderStatus.FINAL_REJECTED)),
        entry(OrderStatus.PENDING_BANK_SIGN, Set.of(OrderStatus.PENDING_PAYMENT)),
        entry(OrderStatus.PENDING_PAYMENT, Set.of(OrderStatus.PENDING_DISBURSE)),
        entry(OrderStatus.PENDING_DISBURSE, Set.of(OrderStatus.DISBURSED)),
        entry(OrderStatus.DISBURSED,       Set.of(OrderStatus.SETTLED, OrderStatus.TERMINATED))
    );

    public void transition(Order order, OrderStatus targetStatus, TriggerSource source) {
        OrderStatus current = OrderStatus.valueOf(order.getStatus());
        Set<OrderStatus> allowed = ALLOWED_TRANSITIONS.get(current);

        if (allowed == null || !allowed.contains(targetStatus)) {
            throw new BizException(ErrorCode.INVALID_STATUS_TRANSITION,
                String.format("%s -> %s (source: %s)", current, targetStatus, source));
        }

        order.changeStatus(targetStatus.getCode());

        if (targetStatus.isTerminal()) {
            order.terminate(targetStatus.getCode(), "trigger by " + source.getCode());
        }
    }

    private static Map.Entry<OrderStatus, Set<OrderStatus>> entry(OrderStatus k, Set<OrderStatus> v) {
        return Map.entry(k, v);
    }
}
