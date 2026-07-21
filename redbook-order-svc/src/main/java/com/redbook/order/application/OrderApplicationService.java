package com.redbook.order.application;

import com.redbook.common.enums.OrderStatus;
import com.redbook.common.enums.TriggerSource;
import com.redbook.common.exception.BizException;
import com.redbook.common.exception.ErrorCode;
import com.redbook.order.domain.Order;
import com.redbook.order.domain.OrderRepository;
import com.redbook.order.domain.OrderStateMachineEvent;
import com.redbook.order.domain.OrderStateMachineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class OrderApplicationService {

    private static final Logger log = LoggerFactory.getLogger(OrderApplicationService.class);

    private final OrderRepository orderRepository;
    private final OrderStateMachineService stateMachineService;

    public OrderApplicationService(OrderRepository orderRepository,
                                    OrderStateMachineService stateMachineService) {
        this.orderRepository = orderRepository;
        this.stateMachineService = stateMachineService;
    }

    // ======================== 创建订单 ========================

    @Transactional
    public Order createOrder(Long userId, Long productId, Long channelId, BigDecimal amount) {
        Order order = new Order();
        order.setOrderNo("RB" + System.currentTimeMillis());
        order.setUserId(userId);
        order.setProductId(productId);
        order.setChannelId(channelId);
        order.setStatus(OrderStatus.NEW.getCode());
        order.setApplyAmount(amount);
        orderRepository.save(order);
        log.info("Order created: {}", order.getOrderNo());
        return order;
    }

    // ======================== 查询 ========================

    public Order findById(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new BizException(ErrorCode.ORDER_NOT_FOUND));
    }

    // ======================== 事件驱动状态流转 ========================

    /**
     * 统一入口：向状态机发送事件，驱动状态流转。
     * 状态机校验转换合法性，非法事件直接抛异常。
     */
    // non-@Transactional: caller (submitInfo/onCreditApproved/...) already provides transaction
    private OrderStatus fireEvent(Order order, OrderStateMachineEvent event,
                                  TriggerSource source, String detail) {
        String fromStatus = order.getStatus();                // 保存旧状态
        OrderStatus newStatus = stateMachineService.fireEvent(order, event, source, detail);
        orderRepository.updateStatus(order.getId(), fromStatus, newStatus.getCode());
        return newStatus;
    }

    // ======================== 便捷方法：用户操作 ========================

    @Transactional
    public void submitInfo(Order order) {
        fireEvent(order, OrderStateMachineEvent.INFO_COMPLETED, TriggerSource.USER, "提交资料");
    }

    @Transactional
    public void signContract(Order order) {
        fireEvent(order, OrderStateMachineEvent.SIGN_COMPLETED, TriggerSource.USER, "签署合同");
    }

    @Transactional
    public void refuseSign(Order order) {
        fireEvent(order, OrderStateMachineEvent.SIGN_REFUSED, TriggerSource.USER, "拒绝签署");
    }

    // ======================== 便捷方法：银行回调 ========================

    @Transactional
    public void onCreditApproved(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.CREDIT_APPROVED, TriggerSource.CHANNEL_CALLBACK, detail);
    }

    @Transactional
    public void onCreditRejected(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.CREDIT_REJECTED, TriggerSource.CHANNEL_CALLBACK, detail);
    }

    @Transactional
    public void onAccountOpened(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.ACCOUNT_OPENED, TriggerSource.CHANNEL_CALLBACK, detail);
    }

    @Transactional
    public void onBankSignCompleted(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.BANK_SIGN_COMPLETED, TriggerSource.CHANNEL_CALLBACK, detail);
    }

    // ======================== 便捷方法：风控回调 ========================

    @Transactional
    public void onWhitelistApproved(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.WHITELIST_APPROVED, TriggerSource.RISK, detail);
    }

    @Transactional
    public void onWhitelistRejected(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.WHITELIST_REJECTED, TriggerSource.RISK, detail);
    }

    @Transactional
    public void onRiskApproved(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.RISK_APPROVED, TriggerSource.RISK, detail);
    }

    @Transactional
    public void onRiskRejected(Order order, String detail) {
        fireEvent(order, OrderStateMachineEvent.RISK_REJECTED, TriggerSource.RISK, detail);
    }

    // ======================== 便捷方法：系统操作 ========================

    @Transactional
    public void payFee(Order order) {
        fireEvent(order, OrderStateMachineEvent.FEE_PAID, TriggerSource.SYSTEM, "服务费支付成功");
    }

    @Transactional
    public void completeDisburse(Order order) {
        fireEvent(order, OrderStateMachineEvent.DISBURSE_COMPLETED, TriggerSource.SYSTEM, "放款完成");
    }

    @Transactional
    public void terminate(Order order) {
        fireEvent(order, OrderStateMachineEvent.TERMINATE, TriggerSource.SYSTEM, "提前终止授信");
    }

    // ======================== 逆向：退回 ========================

    @Transactional
    public void rejectInfo(Order order, String reason) {
        fireEvent(order, OrderStateMachineEvent.INFO_REJECTED, TriggerSource.SYSTEM, reason);
    }

    @Transactional
    public void returnWhitelist(Order order, String reason) {
        fireEvent(order, OrderStateMachineEvent.WHITELIST_RETURN, TriggerSource.RISK, reason);
    }

    @Transactional
    public void returnSign(Order order, String reason) {
        fireEvent(order, OrderStateMachineEvent.SIGN_RETURN, TriggerSource.RISK, reason);
    }

    @Transactional
    public void returnRisk(Order order, String reason) {
        fireEvent(order, OrderStateMachineEvent.RISK_RETURN, TriggerSource.RISK, reason);
    }

    @Transactional
    public void returnFinal(Order order, String reason) {
        fireEvent(order, OrderStateMachineEvent.FINAL_RETURN, TriggerSource.SYSTEM, reason);
    }

    @Transactional
    public void returnBankSign(Order order, String reason) {
        fireEvent(order, OrderStateMachineEvent.BANK_SIGN_RETURN, TriggerSource.SYSTEM, reason);
    }

    // ======================== 逆向：复议（拒绝后重试） ========================

    @Transactional
    public void resubmitWhitelist(Order order) {
        fireEvent(order, OrderStateMachineEvent.WHITELIST_RESUBMIT, TriggerSource.SYSTEM, "白名单复议");
    }

    @Transactional
    public void resubmitCredit(Order order) {
        fireEvent(order, OrderStateMachineEvent.CREDIT_RESUBMIT, TriggerSource.SYSTEM, "重新申请授信");
    }

    @Transactional
    public void resubmitSign(Order order) {
        fireEvent(order, OrderStateMachineEvent.SIGN_RESUBMIT, TriggerSource.USER, "重新签署");
    }

    @Transactional
    public void resubmitFinal(Order order) {
        fireEvent(order, OrderStateMachineEvent.FINAL_RESUBMIT, TriggerSource.SYSTEM, "终审复议");
    }

    // ======================== 逆向：撤销 ========================

    @Transactional
    public void cancel(Order order, String reason) {
        fireEvent(order, OrderStateMachineEvent.USER_CANCEL, TriggerSource.USER, reason);
    }
}
