package com.redbook.common.event;

public class ChannelCallbackEvent extends OrderEvent {
    private String action;
    private String result;
    private String channelData;

    @Override
    public String getRoutingKey() { return "channel.callback." + action; }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }
    public String getChannelData() { return channelData; }
    public void setChannelData(String channelData) { this.channelData = channelData; }
}
