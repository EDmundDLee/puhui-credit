package com.redbook.common.dto;

import java.math.BigDecimal;
import java.util.List;

public class OrderDetailDTO {
    private Long orderId;
    private String orderNo;
    private String status;
    private String statusLabel;
    private String productName;
    private String bankName;
    private BigDecimal applyAmount;
    private BigDecimal approvedAmount;
    private List<AvailableActionDTO> availableActions;
    private List<TimelineEntryDTO> timeline;

    public Long getOrderId() { return orderId; }
    public void setOrderId(Long orderId) { this.orderId = orderId; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStatusLabel() { return statusLabel; }
    public void setStatusLabel(String statusLabel) { this.statusLabel = statusLabel; }
    public String getProductName() { return productName; }
    public void setProductName(String productName) { this.productName = productName; }
    public String getBankName() { return bankName; }
    public void setBankName(String bankName) { this.bankName = bankName; }
    public BigDecimal getApplyAmount() { return applyAmount; }
    public void setApplyAmount(BigDecimal applyAmount) { this.applyAmount = applyAmount; }
    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
    public List<AvailableActionDTO> getAvailableActions() { return availableActions; }
    public void setAvailableActions(List<AvailableActionDTO> availableActions) { this.availableActions = availableActions; }
    public List<TimelineEntryDTO> getTimeline() { return timeline; }
    public void setTimeline(List<TimelineEntryDTO> timeline) { this.timeline = timeline; }
}
