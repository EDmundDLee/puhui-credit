package com.redbook.common.event;

public class BankSignEvent extends OrderEvent {
    private Long channelId;

    @Override
    public String getRoutingKey() { return "order.biz.banksign.submit"; }

    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
}
