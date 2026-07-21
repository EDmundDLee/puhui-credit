package com.redbook.order.interfaces.rest;

import com.redbook.common.dto.AvailableActionDTO;
import com.redbook.common.dto.OrderDetailDTO;
import com.redbook.common.enums.OrderStatus;
import com.redbook.order.domain.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class OrderAssembler {

    public OrderDetailDTO toDetailDTO(Order order) {
        OrderDetailDTO dto = new OrderDetailDTO();
        dto.setOrderId(order.getId());
        dto.setOrderNo(order.getOrderNo());
        dto.setStatus(order.getStatus());
        dto.setStatusLabel(OrderStatus.valueOf(order.getStatus()).getLabel());
        dto.setApplyAmount(order.getApplyAmount());
        dto.setApprovedAmount(order.getApprovedAmount());

        dto.setAvailableActions(buildActions(order));
        dto.setTimeline(List.of()); // 从 state log 表查询

        return dto;
    }

    private List<AvailableActionDTO> buildActions(Order order) {
        List<AvailableActionDTO> actions = new ArrayList<>();
        OrderStatus status = OrderStatus.valueOf(order.getStatus());
        long orderId = order.getId();

        // ---- 正向操作 ----
        switch (status) {
            case PENDING_CREDIT -> actions.add(
                    h5("GO_CREDIT", "申请授信", "/api/v1/channel/credit/apply/" + orderId));
            case PENDING_ACCOUNT -> actions.add(
                    h5("GO_ACCOUNT", "去开户", "/api/v1/channel/account/open/" + orderId));
            case PENDING_BANK_SIGN -> actions.add(
                    h5("GO_BANK_SIGN", "去签字", "/api/v1/channel/banksign/submit/" + orderId));
            case PENDING_DISBURSE, DISBURSED -> {
                actions.add(h5("GO_DRAW", "去支用", "/api/v1/channel/drawdown/apply/" + orderId));
                actions.add(h5("GO_REPAY", "去还款", "/api/v1/channel/repay/apply/" + orderId));
            }
        }

        // ---- 逆向：撤销（放款前的非终态均可取消） ----
        if (status.isCancellable()) {
            actions.add(new AvailableActionDTO("CANCEL", "取消申请", "INTERNAL",
                    "/api/v1/orders/" + orderId + "/cancel"));
        }

        // ---- 逆向：复议（拒绝后可重新提交） ----
        switch (status) {
            case WHITELIST_REJECTED -> actions.add(internal("RESUBMIT", "重新提交白名单"));
            case CREDIT_REJECTED    -> actions.add(internal("RESUBMIT", "重新申请授信"));
            case SIGN_REJECTED      -> actions.add(internal("RESUBMIT", "重新签署"));
            case FINAL_REJECTED     -> actions.add(internal("RESUBMIT", "终审复议"));
        }

        // ---- 逆向：退回 ----
        switch (status) {
            case PENDING_INFO      -> actions.add(internal("RETURN", "驳回资料"));
            case PENDING_WHITELIST -> actions.add(internal("RETURN", "退回补资料"));
            case PENDING_SIGN      -> actions.add(internal("RETURN", "退回重新签约"));
            case PENDING_RISK      -> actions.add(internal("RETURN", "风控退回"));
            case PENDING_FINAL     -> actions.add(internal("RETURN", "终审退回"));
            case PENDING_BANK_SIGN -> actions.add(internal("RETURN", "银行签约退回"));
        }

        // ---- 终态 ----
        if (status.isTerminal() && actions.isEmpty()) {
            actions.add(new AvailableActionDTO("VIEW_DETAIL", "查看详情", "VIEW_DETAIL", null));
        }

        return actions;
    }

    private AvailableActionDTO h5(String action, String label, String url) {
        return new AvailableActionDTO(action, label, "H5_REDIRECT", url);
    }

    private AvailableActionDTO internal(String action, String label) {
        return new AvailableActionDTO(action, label, "INTERNAL", null);
    }
}
