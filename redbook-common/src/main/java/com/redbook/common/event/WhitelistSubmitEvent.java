package com.redbook.common.event;

public class WhitelistSubmitEvent extends OrderEvent {
    private Long userId;
    private Long productId;

    @Override
    public String getRoutingKey() { return "order.biz.whitelist.submit"; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
}
