package com.necrozd.client.modules.movement;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Fluid surface movement; Solid uses a local collision shape rather than spoofing ground packets. */
public final class JesusModule extends Module {
    private static volatile boolean solidActive;
    private final ModeSetting mode=add(new ModeSetting("mode","Mode","Режим","Dolphin gently rises; Solid adds a local fluid-surface collision.","Dolphin плавно поднимает; Solid добавляет локальную коллизию поверхности жидкости.",0,"Dolphin","Solid"));
    public JesusModule(){super("jesus","Jesus","Иисус","Smooth movement over water and lava surfaces.","Плавное движение по поверхности воды и лавы.",ModuleCategory.MOVEMENT,false);}
    @Override public void onEnable(){sync();}
    @Override public void onTick(MinecraftClient client){
        sync();
        if(client==null||client.player==null||client.world==null||client.player.isSpectator()||client.player.hasVehicle())return;
        var player=client.player;
        if(!player.isTouchingWater()&&!player.isInLava())return;
        if(player.isSubmergedInWater()||player.isSwimming()||player.isSneaking())return;
        if(mode.is("Dolphin")&&!player.isOnGround()){
            var velocity=player.getVelocity();
            if(velocity.y<0.08)player.setVelocity(velocity.x,Math.min(0.12,velocity.y+0.035),velocity.z);
        }
    }
    private void sync(){solidActive=isEnabled()&&mode.is("Solid");}
    public static boolean solidSurfaceActive(){return solidActive;}
    @Override public void onDisable(){solidActive=false;}
    @Override public void onWorldChange(){solidActive=false;}
}
