package com.redbook.common.dto;

public class AvailableActionDTO {
    private String action;
    private String label;
    private String type; // H5_REDIRECT, INTERNAL, VIEW_DETAIL
    private String url;

    public AvailableActionDTO() {}
    public AvailableActionDTO(String action, String label, String type, String url) {
        this.action = action; this.label = label; this.type = type; this.url = url;
    }

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
}
