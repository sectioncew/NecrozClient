package com.necrozd.client.util;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleManager;
import com.necrozd.client.core.Setting;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Cheap "is module/setting enabled" checks for mixin hot paths.
 *
 * The registry is rebuilt only when the module revision changes, so a call
 * from e.g. Entity.pushAwayFrom does not scan every module every time.
 */
public final class MixinHelper {

    private MixinHelper() {}

    private record Cache(long revision, Map<String, Boolean> enabled,
                         Map<String, Boolean> settings) { }

    private static volatile Cache cache = new Cache(-1L, Map.of(), Map.of());

    private static Cache snapshot() {
        ModuleManager manager = NecrozDLCClient.MODULES;
        if (manager == null) return cache;
        long revision = manager.revision();
        Cache current = cache;
        if (current.revision() == revision) return current;

        Map<String, Boolean> enabled = new HashMap<>();
        Map<String, Boolean> settings = new HashMap<>();
        for (Module module : manager.all()) {
            String id = module.getId();
            enabled.put(id, module.isEnabled());
            for (Setting setting : module.getSettings()) {
                if (setting.type().equals("boolean")) {
                    settings.put(id + "." + setting.getId(),
                            Boolean.parseBoolean(setting.write().getAsString()));
                }
            }
        }
        Cache next = new Cache(revision, Collections.unmodifiableMap(enabled),
                Collections.unmodifiableMap(settings));
        cache = next;
        return next;
    }

    /** True when any of the given module IDs is registered and enabled. */
    public static boolean isEnabled(String... ids) {
        if (ids == null || ids.length == 0) return false;
        Map<String, Boolean> enabled = snapshot().enabled();
        for (String id : ids) {
            if (id != null && Boolean.TRUE.equals(enabled.get(id))) return true;
        }
        return false;
    }

    /** True when the named module is enabled and its boolean setting is true. */
    public static boolean isSettingEnabled(String moduleId, String settingId) {
        if (moduleId == null || settingId == null) return false;
        Cache current = snapshot();
        return Boolean.TRUE.equals(current.enabled().get(moduleId))
                && Boolean.TRUE.equals(current.settings().get(moduleId + "." + settingId));
    }
}
