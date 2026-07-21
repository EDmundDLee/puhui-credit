package com.redbook.common.event;

public class AccountOpenEvent extends OrderEvent {
    private Long channelId;
    private String creditResult;

    @Override
    public String getRoutingKey() { return "order.biz.account.open"; }

    public Long getChannelId() { return channelId; }
    public void setChannelId(Long channelId) { this.channelId = channelId; }
    public String getCreditResult() { return creditResult; }
    public void setCreditResult(String creditResult) { this.creditResult = creditResult; }
}
