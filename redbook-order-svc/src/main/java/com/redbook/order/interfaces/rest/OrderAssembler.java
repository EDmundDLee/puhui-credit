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

        switch (status) {
            case PENDING_CREDIT -> actions.add(
                    new AvailableActionDTO("GO_CREDIT", "申请授信", "H5_REDIRECT",
                            "/api/v1/channel/credit/apply/" + order.getId()));
            case PENDING_ACCOUNT -> actions.add(
                    new AvailableActionDTO("GO_ACCOUNT", "去开户", "H5_REDIRECT",
                            "/api/v1/channel/account/open/" + order.getId()));
            case PENDING_BANK_SIGN -> actions.add(
                    new AvailableActionDTO("GO_BANK_SIGN", "去签字", "H5_REDIRECT",
                            "/api/v1/channel/banksign/submit/" + order.getId()));
            case PENDING_DISBURSE, DISBURSED -> {
                actions.add(new AvailableActionDTO("GO_DRAW", "去支用", "H5_REDIRECT",
                        "/api/v1/channel/drawdown/apply/" + order.getId()));
                actions.add(new AvailableActionDTO("GO_REPAY", "去还款", "H5_REDIRECT",
                        "/api/v1/channel/repay/apply/" + order.getId()));
            }
            case WHITELIST_REJECTED, CREDIT_REJECTED, FINAL_REJECTED, TERMINATED ->
                    actions.add(new AvailableActionDTO("VIEW_DETAIL", "查看详情", "VIEW_DETAIL", null));
            default -> {}
        }

        return actions;
    }
}
