package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.social.SocialManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Prevents combat modules from attacking friends or staff.
 * Combat modules should consult {@link #isProtected(Entity)}.
 */
public final class NoFriendDamageModule extends Module {

    private static volatile boolean protectFriends = true;
    private static volatile boolean protectStaff = true;

    private final BooleanSetting friendsSetting = add(new BooleanSetting(
            "protect_friends", "Protect Friends", "Защищать друзей",
            "Combat modules ignore friends.",
            "Боевые модули игнорируют друзей.", true));

    private final BooleanSetting staffSetting = add(new BooleanSetting(
            "protect_staff", "Protect Staff", "Защищать стафф",
            "Combat modules ignore staff members.",
            "Боевые модули игнорируют участников стаффа.", true));

    public NoFriendDamageModule() {
        super("no_friend_damage", "No Friend Damage", "Не бить друзей",
                "Combat modules ignore friends and staff.",
                "Боевые модули игнорируют друзей и стафф.",
                ModuleCategory.COMBAT, true);
    }

    @Override
    public void onEnable() {
        sync();
    }

    @Override
    public void onDisable() {
        protectFriends = false;
        protectStaff = false;
    }

    @Override
    public void onShutdown() {
        protectFriends = false;
        protectStaff = false;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        // Keep static flags in sync when settings are changed from GUI.
        sync();
    }

    private void sync() {
        protectFriends = friendsSetting.get();
        protectStaff = staffSetting.get();
    }

    /**
     * Returns true when the entity must not be attacked by combat modules.
     */
    public static boolean isProtected(Entity entity) {
        if (!(entity instanceof PlayerEntity player)) return false;
        String name = player.getName().getString();
        if (name == null || name.isEmpty()) return false;
        if (protectFriends && SocialManager.isFriend(name)) return true;
        if (protectStaff && SocialManager.isStaff(name)) return true;
        return false;
    }
}
