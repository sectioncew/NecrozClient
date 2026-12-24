package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** Client-only death feedback. Triggered by the entity status packet, never sends gameplay packets. */
public final class KillEffectsModule extends Module {
    private final BooleanSetting lightning=add(new BooleanSetting("lightning","Lightning","Молния","Render a cosmetic lightning bolt.","Показать декоративную молнию.",true));
    private final BooleanSetting particles=add(new BooleanSetting("particles","Particles","Частицы","Emit an electric particle burst.","Создать всплеск электрических частиц.",true));
    private final BooleanSetting sound=add(new BooleanSetting("sound","Sound","Звук","Play a local kill confirmation sound.","Проиграть локальный звук подтверждения.",true));
    private final NumberSetting volume=add(NumberSetting.ofDouble("volume","Volume","Громкость","Local sound volume.","Громкость звука.",0.7,0.0,1.0,0.05,""));
    public KillEffectsModule(){super("kill_effects","KillEffects","Эффекты убийства","Visual and audio feedback for confirmed entity deaths.","Визуальный и звуковой отклик при подтверждённой смерти сущности.",ModuleCategory.RENDER,false);}
    public static void onEntityStatus(Entity entity,byte status){
        MinecraftClient client=MinecraftClient.getInstance();
        if(status!=3||client==null||client.player==null||client.world==null||entity==null||entity==client.player)return;
        Module module=com.necrozd.client.NecrozDLCClient.MODULES.byId("kill_effects");
        if(!(module instanceof KillEffectsModule effects)||!effects.isEnabled())return;
        Vec3d pos=entity.getPos();
        if(effects.lightning.get()){
            // Cosmetic particles represent lightning without spawning a server entity.
            client.world.addParticle(ParticleTypes.ELECTRIC_SPARK,pos.x,pos.y+entity.getHeight()*0.5,pos.z,0.0,0.08,0.0);
            client.world.addParticle(ParticleTypes.FLASH,pos.x,pos.y+entity.getHeight(),pos.z,0.0,0.0,0.0);
        }
        if(effects.particles.get())for(int i=0;i<8;i++){
            double a=i*0.7853981633974483;
            client.world.addParticle(ParticleTypes.CRIT,pos.x,pos.y+0.8,pos.z,Math.cos(a)*0.12,0.06,Math.sin(a)*0.12);
        }
        if(effects.sound.get()&&effects.volume.get()>0.0)
            client.world.playSound(client.player,pos.x,pos.y,pos.z,SoundEvents.ENTITY_PLAYER_LEVELUP,SoundCategory.PLAYERS,(float)effects.volume.get(),1.15F);
    }
}
