package com.necrozd.client.modules.movement;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Vec3d;

/** Gentle client-side liquid movement; avoids spoofed on-ground flags and packet bursts. */
public final class JesusModule extends Module {
    private final ModeSetting mode=add(new ModeSetting("mode","Mode","Режим","Water movement style.","Режим движения по воде.",0,"Dolphin","Solid"));
    private boolean applied;
    public JesusModule(){super("jesus","Jesus","Иисус","Smooth movement over water with environment checks.","Плавное движение по воде с проверкой окружения.",ModuleCategory.MOVEMENT,false);}
    @Override public void onTick(MinecraftClient client){
        if(client==null||client.player==null||client.world==null||client.player.isSpectator()||client.player.hasVehicle()){applied=false;return;}
        var p=client.player;
        if(!p.isTouchingWater()||p.isSubmergedInWater()||p.isSwimming()||p.isSneaking()||p.isFallFlying()||p.isOnGround()){applied=false;return;}
        Vec3d v=p.getVelocity();
        if(mode.is("Dolphin")){if(v.y<0.08) p.setVelocity(v.x,Math.min(0.12, v.y+0.035),v.z);}
        else {double surface=p.getY()+p.getHeight(); if(v.y<0.0)p.setVelocity(v.x,Math.max(-0.015,v.y*0.25),v.z);}
        applied=true;
    }
    @Override public void onDisable(){applied=false;}
    @Override public void onWorldChange(){applied=false;}
}
