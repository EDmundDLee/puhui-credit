package com.redbook.common.event;

import java.io.Serializable;
import java.util.List;

public class ChannelConfigChangedEvent implements Serializable {
    private static final long serialVersionUID = 1L;

    private List<Long> changedChannelIds;

    public String getRoutingKey() { return "channel.config.changed"; }

    public List<Long> getChangedChannelIds() { return changedChannelIds; }
    public void setChangedChannelIds(List<Long> changedChannelIds) { this.changedChannelIds = changedChannelIds; }
}
