package com.gbkarena.model;

public enum EventType {
    FOOTBALL("Football"),
    CONCERT("Concert");

    private final String label;

    EventType(String label) { this.label = label; }

    public String getLabel() { return label; }
}
