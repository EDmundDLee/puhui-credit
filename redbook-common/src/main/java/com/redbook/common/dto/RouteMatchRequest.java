package com.redbook.common.dto;

import java.math.BigDecimal;

public class RouteMatchRequest {
    private Long productId;
    private Long userId;
    private BigDecimal amount;

    public RouteMatchRequest() {}
    public RouteMatchRequest(Long productId, Long userId, BigDecimal amount) {
        this.productId = productId; this.userId = userId; this.amount = amount;
    }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
