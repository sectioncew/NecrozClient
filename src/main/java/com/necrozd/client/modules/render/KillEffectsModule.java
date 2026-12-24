package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LightningEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.Vec3d;

/** Client-only kill feedback. Cosmetic lightning is inserted into the local world; no packet is sent. */
public final class KillEffectsModule extends Module {
    private static int cosmeticEntityId=-1;
    private final BooleanSetting lightning=add(new BooleanSetting("lightning","Lightning","Молния","Spawn a cosmetic client-only lightning bolt.","Создать декоративную молнию только на клиенте.",true));
    private final BooleanSetting particles=add(new BooleanSetting("particles","Particles","Частицы","Emit an electric particle burst.","Создать всплеск электрических частиц.",true));
    private final BooleanSetting sound=add(new BooleanSetting("sound","Sound","Звук","Play a local kill confirmation sound.","Проиграть локальный звук подтверждения.",true));
    private final NumberSetting volume=add(NumberSetting.ofDouble("volume","Volume","Громкость","Local sound volume.","Громкость звука.",0.7,0.0,1.0,0.05,""));
    public KillEffectsModule(){super("kill_effects","KillEffects","Эффекты убийства","Visual lightning, particles and sound for confirmed entity deaths.","Визуальная молния, частицы и звук при подтверждённой смерти сущности.",ModuleCategory.RENDER,false);}
    public static void onEntityStatus(Entity entity,byte status){
        MinecraftClient client=MinecraftClient.getInstance();
        if(status!=3||client==null||client.player==null||client.world==null||entity==null||entity==client.player)return;
        Module module=com.necrozd.client.NecrozDLCClient.MODULES.byId("kill_effects");
        if(!(module instanceof KillEffectsModule effects)||!effects.isEnabled())return;
        Vec3d pos=entity.getPos();
        if(effects.lightning.get()){
            LightningEntity bolt=new LightningEntity(EntityType.LIGHTNING_BOLT,client.world);
            bolt.setCosmetic(true);
            bolt.refreshPositionAfterTeleport(pos.x,pos.y,pos.z);
            bolt.setId(cosmeticEntityId--);
            client.world.addEntity(bolt);
            client.world.addParticle(ParticleTypes.FLASH,pos.x,pos.y+entity.getHeight(),pos.z,0.0,0.0,0.0);
        }
        if(effects.particles.get())for(int i=0;i<12;i++){
            double angle=i*0.5235987755982988;
            client.world.addParticle(ParticleTypes.ELECTRIC_SPARK,pos.x,pos.y+0.8,pos.z,Math.cos(angle)*0.16,0.08,Math.sin(angle)*0.16);
            client.world.addParticle(ParticleTypes.CRIT,pos.x,pos.y+0.8,pos.z,Math.cos(angle)*0.10,0.04,Math.sin(angle)*0.10);
        }
        if(effects.sound.get()&&effects.volume.get()>0.0)
            client.world.playSound(client.player,pos.x,pos.y,pos.z,SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER,SoundCategory.PLAYERS,(float)effects.volume.get(),1.15F);
    }
    @Override public void onDisable(){}
    @Override public void onWorldChange(){cosmeticEntityId=-1;}
}
