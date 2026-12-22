package com.necrozd.client.modules.player;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.social.SocialManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import org.lwjgl.glfw.GLFW;

/** Toggles the player under the crosshair in the persistent friends list. */
public final class MiddleClickFriendModule extends Module {

    private boolean wasPressed;

    public MiddleClickFriendModule() {
        super("middle_click_friend", "Middle Click Friend", "Друг по нажатию колеса",
                "Middle-click a player to add or remove them from your friends list.",
                "Нажмите колёсико на игроке, чтобы добавить его в друзья или удалить.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.getWindow() == null) return;
        boolean pressed = client.currentScreen == null
                && GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_MIDDLE)
                == GLFW.GLFW_PRESS;
        if (!pressed || wasPressed) {
            wasPressed = pressed;
            return;
        }
        wasPressed = true;

        if (client.player == null || !(client.crosshairTarget instanceof EntityHitResult hit)
                || !(hit.getEntity() instanceof PlayerEntity target)
                || target == client.player) return;

        String name = target.getName().getString();
        if (SocialManager.isFriend(name)) {
            SocialManager.removeFriend(name);
            client.player.sendMessage(Text.literal("[NECROZDLC] Removed friend: " + name), false);
        } else {
            SocialManager.addFriend(name);
            client.player.sendMessage(Text.literal("[NECROZDLC] Added friend: " + name), false);
        }
    }

    @Override
    public void onDisable() {
        wasPressed = false;
    }
}
