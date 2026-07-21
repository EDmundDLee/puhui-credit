package com.redbook.common.dto;

import java.time.LocalDateTime;

public class TimelineEntryDTO {
    private String status;
    private String label;
    private LocalDateTime time;
    private boolean active;

    public TimelineEntryDTO() {}
    public TimelineEntryDTO(String status, String label, LocalDateTime time, boolean active) {
        this.status = status; this.label = label; this.time = time; this.active = active;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public LocalDateTime getTime() { return time; }
    public void setTime(LocalDateTime time) { this.time = time; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
