package com.redbook.order.domain;

import com.baomidou.mybatisplus.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@TableName("t_order")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private Long productId;
    private Long channelId;

    private String status;
    private String subStatus;

    private BigDecimal applyAmount;
    private BigDecimal approvedAmount;
    private String creditNo;
    private String accountNo;

    private LocalDateTime creditTime;
    private LocalDateTime accountOpenTime;
    private LocalDateTime bankSignTime;
    private LocalDateTime disburseTime;

    private String terminalStatus;
    private LocalDateTime terminalTime;
    private String terminalReason;

    @Version
    private Integer version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // -- domain methods --

    public void changeStatus(String newStatus) {
        this.status = newStatus;
    }

    public void terminate(String terminalStatus, String reason) {
        this.terminalStatus = terminalStatus;
        this.terminalReason = reason;
        this.terminalTime = LocalDateTime.now();
    }

    public boolean isTerminal() {
        return terminalStatus != null;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getOrderNo() { return orderNo; }
    public void setOrderNo(String orderNo) { this.orderNo = orderNo; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getSubStatus() { return subStatus; }
    public void setSubStatus(String subStatus) { this.subStatus = subStatus; }
    public BigDecimal getApplyAmount() { return applyAmount; }
    public void setApplyAmount(BigDecimal applyAmount) { this.applyAmount = applyAmount; }
    public BigDecimal getApprovedAmount() { return approvedAmount; }
    public void setApprovedAmount(BigDecimal approvedAmount) { this.approvedAmount = approvedAmount; }
    public String getCreditNo() { return creditNo; }
    public void setCreditNo(String creditNo) { this.creditNo = creditNo; }
    public String getAccountNo() { return accountNo; }
    public void setAccountNo(String accountNo) { this.accountNo = accountNo; }
    public LocalDateTime getCreditTime() { return creditTime; }
    public void setCreditTime(LocalDateTime creditTime) { this.creditTime = creditTime; }
    public LocalDateTime getAccountOpenTime() { return accountOpenTime; }
    public void setAccountOpenTime(LocalDateTime accountOpenTime) { this.accountOpenTime = accountOpenTime; }
    public LocalDateTime getBankSignTime() { return bankSignTime; }
    public void setBankSignTime(LocalDateTime bankSignTime) { this.bankSignTime = bankSignTime; }
    public LocalDateTime getDisburseTime() { return disburseTime; }
    public void setDisburseTime(LocalDateTime disburseTime) { this.disburseTime = disburseTime; }
    public String getTerminalStatus() { return terminalStatus; }
    public void setTerminalStatus(String terminalStatus) { this.terminalStatus = terminalStatus; }
    public LocalDateTime getTerminalTime() { return terminalTime; }
    public void setTerminalTime(LocalDateTime terminalTime) { this.terminalTime = terminalTime; }
    public String getTerminalReason() { return terminalReason; }
    public void setTerminalReason(String terminalReason) { this.terminalReason = terminalReason; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
