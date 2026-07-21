package com.redbook.common.event;

public class RiskSubmitEvent extends OrderEvent {
    private String signResult;

    @Override
    public String getRoutingKey() { return "order.biz.risk.submit"; }

    public String getSignResult() { return signResult; }
    public void setSignResult(String signResult) { this.signResult = signResult; }
}
