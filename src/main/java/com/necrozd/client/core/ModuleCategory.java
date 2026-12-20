package com.necrozd.client.core;

public enum ModuleCategory {

    COMBAT("Combat", "Бой", 0xFFFF4D6D),
    MOVEMENT("Movement", "Движение", 0xFF34D399),
    RENDER("Render", "Рендер", 0xFFF472B6),
    PLAYER("Player", "Игрок", 0xFF60A5FA),
    HUD("HUD", "HUD", 0xFFA78BFA),
    MISC("Misc", "Разное", 0xFFFBBF24);

    private final String en;
    private final String ru;
    private final int tint;

    ModuleCategory(String en, String ru, int tint) {
        this.en = en;
        this.ru = ru;
        this.tint = tint;
    }

    public String label() {
        return Lang.get(en, ru);
    }

    public String englishName() {
        return en;
    }

    public int tint() {
        return tint;
    }
}
