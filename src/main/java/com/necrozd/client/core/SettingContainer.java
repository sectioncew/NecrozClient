package com.necrozd.client.core;

import java.util.List;

/** Контейнер настроек модуля. */
public interface SettingContainer {

    List<Setting> getSettings();

    Setting getSetting(String settingId);

    void resetSettings();
}
