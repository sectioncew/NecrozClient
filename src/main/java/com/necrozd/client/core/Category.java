package com.necrozd.client.core;

public enum Category {
    COMBAT("Combat", "Бой"),
    MOVEMENT("Movement", "Движение"),
    RENDER("Render", "Рендер"),
    PLAYER("Player", "Игрок"),
    HUD("HUD", "HUD"),
    MISC("Misc", "Разное");

    private final String enName;
    private final String ruName;

    Category(String enName, String ruName) {
        this.enName = enName;
        this.ruName = ruName;
    }

    public String getDisplayName(boolean russian) {
        return russian ? ruName : enName;
    }
}