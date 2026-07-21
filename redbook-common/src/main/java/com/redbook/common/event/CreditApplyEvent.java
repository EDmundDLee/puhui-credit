package com.redbook.common.event;

import java.math.BigDecimal;

public class CreditApplyEvent extends OrderEvent {
    private Long channelId;
    private Long productId;
    private BigDecimal amount;

    @Override
    public String getRoutingKey() { return "order.biz.credit.apply"; }

    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
}
