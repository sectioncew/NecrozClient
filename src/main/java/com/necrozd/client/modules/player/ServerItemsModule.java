package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.util.InventoryActionGuard;
import com.necrozd.client.util.Notifications;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.BundleContentsComponent;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;

public final class ServerItemsModule extends Module {
    private static final int TRAPKA=0, PLAST=1, DISORIENT=2, DUST=3, FIRE=4, AURA=5, FREEZE=6;
    private static final String[][] TOKENS = {
            {"трапка","trapka"}, {"пласт"}, {"дезориентация","disorientation"},
            {"явная пыль","explicit dust"}, {"огненный смерч","смерч","огненный шар","fireball"},
            {"божья аура","god aura"}, {"заморозка","freeze"}
    };
    private final KeySetting[] binds = new KeySetting[7];
    private final boolean[] wasPressed = new boolean[7];
    private final ModeSetting mode = add(new ModeSetting(
            "mode", "Mode", "Режим работы",
            "Normal: manual binds; Smart: automated combat use; Maximum: manual and smart.", 
            "Normal: ручные бинды; Smart: автоматическое применение; Maximum: оба режима.", 0,
            "Normal", "Smart", "Maximum"));
    private final BooleanSetting bundleExtract = add(new BooleanSetting(
            "bundle_extract", "Bundle Extract", "Брать из мешков",
            "Allow safe extraction of matching special items from bundles.",
            "Разрешить безопасное извлечение спецпредметов из мешков.", true));
    private final BooleanSetting[] autoItems = new BooleanSetting[7];
    private final NumberSetting[] hpThresholds = new NumberSetting[7];
    private final NumberSetting[] enemyDistances = new NumberSetting[7];
    private final NumberSetting[] cooldowns = new NumberSetting[7];
    private final BooleanSetting inventoryRefill = add(new BooleanSetting(
            "inventory_refill","Inventory Refill","Брать из инвентаря",
            "Move a matching item from slots 9–35 into the hotbar before use.",
            "Переносить найденный спецпредмет из слотов 9–35 в хотбар.",true));
    private final BooleanSetting smartPitch = add(new BooleanSetting(
            "smart_pitch","Smart Pitch","Умный наклон",
            "Adjust view pitch while using Plast.","Менять наклон взгляда при использовании Пласта.",false));
    private final ModeSetting pitchMode = add(new ModeSetting(
            "pitch_mode","Pitch Mode","Режим наклона",
            "Aim down at the ground or straight ahead.","Направление наклона: вниз или прямо.",0,"Ground","Forward"));
    private final BooleanSetting autoDust = add(new BooleanSetting(
            "auto_dust","Auto Dust","Авто-пыль",
            "Use Explicit Dust when an invisible player is nearby.","Использовать Явную пыль рядом с невидимым игроком.",false));
    private final NumberSetting dustRange = add(NumberSetting.ofDouble(
            "dust_range","Dust Range","Радиус пыли",
            "Maximum distance for invisible-player detection.","Дистанция обнаружения невидимого игрока.",8.0,3.0,16.0,1.0,"m"));
    private int lastDustAttemptAge=Integer.MIN_VALUE;
    private float restorePitch;
    private boolean pitchChanged;
    private int phase; // 0 idle, 1 refill wait, 2 select, 3 activate, 4 restore
    private int targetSlot=-1, restoreSlot=-1, pendingKind=-1, phaseAge=-1;
    private Object lastWorld;
    private final int[] lastAutoUseAge = {-100000, -100000, -100000, -100000, -100000, -100000, -100000};
    private int lastCombatActivityAge = Integer.MIN_VALUE;
    private int lastHealthSampleAge = Integer.MIN_VALUE;
    private float lastHealthSample = 20.0F;
    private boolean combatWindowActionUsed;
    private int bundleSlot = -1;
    private int bundleHotbarSlot = -1;

    public ServerItemsModule() {
        super("server_items","Server Items","Серверные предметы",
                "Use named FunTime, SpookyTime and HolyWorld items safely.",
                "Безопасное использование именных серверных предметов.",ModuleCategory.PLAYER,false);
        add(new KeySetting("bind","Module Bind","Бинд модуля","Toggle Server Items module.","Переключить модуль серверных предметов.",-1));
        binds[TRAPKA]=add(new KeySetting("trapka","Trapka","Трапка","Use Trapka.","Использовать Трапку.",-3));
        binds[PLAST]=add(new KeySetting("plast","Plast","Пласт","Use Plast.","Использовать Пласт.",-4));
        binds[DISORIENT]=add(new KeySetting("disorient","Disorientation","Дезориентация","Use Disorientation.","Использовать Дезориентацию.",-1));
        binds[DUST]=add(new KeySetting("dust","Explicit Dust","Явная пыль","Use Explicit Dust.","Использовать Явную пыль.",-1));
        binds[FIRE]=add(new KeySetting("fireball","Fireball","Огненный смерч","Use Fireball.","Использовать Огненный смерч.",-1));
        binds[AURA]=add(new KeySetting("aura","God Aura","Божья аура","Use God Aura.","Использовать Божью ауру.",-1));
        binds[FREEZE]=add(new KeySetting("freeze","Freeze","Заморозка","Use Freeze Snowball.","Использовать Заморозку.",-1));
        String[] itemNames = {"Trapka", "Plast", "Disorientation", "Explicit Dust", "Firestorm", "God Aura", "Freeze"};
        String[] itemNamesRu = {"Трапка", "Пласт", "Дезориентация", "Явная пыль", "Огненный смерч", "Божья аура", "Заморозка"};
        String[] itemIds = {"trapka", "plast", "disorient", "dust", "fireball", "aura", "freeze"};
        for (int i = 0; i < 7; i++) {
            autoItems[i] = add(new BooleanSetting("auto_" + itemIds[i], "Auto " + itemNames[i],
                    "Авто: " + itemNamesRu[i], "Allow Smart mode to use this item automatically.",
                    "Разрешить автоматическое применение предмета в Smart-режиме.", false));
            hpThresholds[i] = add(NumberSetting.ofDouble("hp_" + itemIds[i], itemNames[i] + " HP Threshold",
                    itemNamesRu[i] + ": порог HP", "Health threshold for defensive use.",
                    "Порог здоровья для защитного применения.", 8.0, 1.0, 20.0, 0.5, " HP"));
            enemyDistances[i] = add(NumberSetting.ofDouble("distance_" + itemIds[i], itemNames[i] + " Enemy Distance",
                    itemNamesRu[i] + ": дистанция врага", "Maximum enemy distance for automatic use.",
                    "Максимальная дистанция врага для авто-применения.", i == DUST ? 9.0 : 4.5, 1.0, 12.0, 0.5, "m"));
            cooldowns[i] = add(NumberSetting.ofInt("cooldown_" + itemIds[i], itemNames[i] + " Cooldown",
                    itemNamesRu[i] + ": кулдаун", "Minimum time between automatic uses.",
                    "Минимальный интервал между авто-применениями.", 1500, 250, 10000, "ms"));
        }
    }

    @Override public void onTick(MinecraftClient client) {
        if (client==null || client.player==null || client.world==null || client.interactionManager==null
                || client.getWindow()==null || client.currentScreen!=null || !client.player.isAlive()
                || PanicModule.isPanicking()) {
            clearPending(client); resetEdges(); return;
        }
        if (lastWorld!=client.world) {
            lastWorld=client.world;
            clearPending(client);
            java.util.Arrays.fill(lastAutoUseAge, -100000);
            lastCombatActivityAge=Integer.MIN_VALUE;
            lastHealthSampleAge=Integer.MIN_VALUE;
            lastHealthSample=client.player.getHealth();
            combatWindowActionUsed=false;
        }
        ClientPlayerEntity player=client.player;
        if (phase!=0) {
            if (phase==5) {
                if (player.age <= phaseAge) return;
                if (player.currentScreenHandler.syncId != 0 || bundleSlot < 0
                        || bundleHotbarSlot < 0 || !InventoryActionGuard.tryAcquire(client)) return;
                client.interactionManager.clickSlot(0, bundleSlot, 1, SlotActionType.PICKUP, player);
                phase = 6; phaseAge = player.age; return;
            }
            if (phase==6) {
                if (player.age <= phaseAge) return;
                ItemStack cursor = player.currentScreenHandler.getCursorStack();
                if (!matches(cursor, pendingKind)) { clearPending(client); return; }
                if (!InventoryActionGuard.tryAcquire(client)) return;
                client.interactionManager.clickSlot(0, bundleHotbarSlot, 0, SlotActionType.PICKUP, player);
                phase = 7; phaseAge = player.age; return;
            }
            if (phase==7) {
                if (player.age <= phaseAge) return;
                targetSlot = findHotbar(client, pendingKind);
                if (targetSlot < 0) { clearPending(client); return; }
                phase = 2;
            }
            if (phase==1) {
                if (player.age<=phaseAge) return;
                targetSlot=findHotbar(client,pendingKind);
                if (targetSlot<0) { clearPending(client); return; }
                phase=2;
            }
            if (phase==2) {
                if (!InventoryActionGuard.tryAcquire(client)) return;
                restoreSlot=player.getInventory().selectedSlot;
                if (targetSlot!=restoreSlot) {
                    player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(targetSlot));
                    player.getInventory().selectedSlot=targetSlot;
                }
                phase=3; phaseAge=player.age; return;
            }
            if (phase==3 && player.age>phaseAge) {
                if (!InventoryActionGuard.tryAcquire(client)) return;
                if (player.getInventory().selectedSlot==targetSlot) {
                    client.interactionManager.interactItem(player,Hand.MAIN_HAND);
                    player.swingHand(Hand.MAIN_HAND);
                }
                if (pendingKind==PLAST && pitchChanged) { player.setPitch(restorePitch); pitchChanged=false; }
                phase=4; phaseAge=player.age; return;
            }
            if (phase==4 && player.age>phaseAge) {
                if (!InventoryActionGuard.tryAcquire(client)) return;
                if (restoreSlot>=0 && restoreSlot!=player.getInventory().selectedSlot) {
                    player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(restoreSlot));
                    player.getInventory().selectedSlot=restoreSlot;
                }
                clearPending(client);
            }
            return;
        }
        if (!mode.is("Normal")) {
            int smartItem = chooseSmartItem(client);
            if (smartItem >= 0) {
                lastAutoUseAge[smartItem] = player.age;
                if (smartItem != DUST) combatWindowActionUsed = true;
                queueUse(client, smartItem, true);
                if (phase != 0) return;
            }
        }
        if (mode.is("Smart")) return;
        long window=client.getWindow().getHandle();
        for (int i=0;i<binds.length;i++) {
            boolean pressed=isPressed(window,binds[i].getKeyCode());
            if (pressed && !wasPressed[i]) queueUse(client,i);
            wasPressed[i]=pressed;
            if (phase!=0) return;
        }
    }

    public boolean setMode(String value) { return mode.set(value); }
    public String getMode() { return mode.get(); }
    public boolean setAuto(String item, boolean enabled) {
        for (int i = 0; i < 7; i++) if (binds[i].getId().equalsIgnoreCase(item)
                || (i == DUST && "explicit_dust".equalsIgnoreCase(item))) { autoItems[i].set(enabled); return true; }
        return false;
    }

    private void queueUse(MinecraftClient client,int kind) { queueUse(client, kind, false); }

    private void queueUse(MinecraftClient client,int kind, boolean smart) {
        int slot=findHotbar(client,kind);
        if (slot<0 && inventoryRefill.get()) {
            int source=findInventory(client,kind);
            if (source>=0 && InventoryActionGuard.tryAcquire(client)) {
                int hotbar=emptyHotbar(client);
                if (hotbar<0) hotbar=client.player.getInventory().selectedSlot;
                client.interactionManager.clickSlot(client.player.currentScreenHandler.syncId,source,hotbar,
                        SlotActionType.SWAP,client.player);
                pendingKind=kind; targetSlot=hotbar; phase=1; phaseAge=client.player.age;
                return;
            }
        }
        if (slot < 0 && (!smart || mode.is("Maximum")) && bundleExtract.get()
                && client.player.currentScreenHandler.getCursorStack().isEmpty()) {
            int foundBundle = findBundle(client, kind);
            int empty = emptyHotbar(client);
            if (foundBundle >= 0 && empty >= 0 && client.player.currentScreenHandler.syncId == 0) {
                if (!InventoryActionGuard.tryAcquire(client)) return;
                pendingKind = kind; bundleSlot = foundBundle; bundleHotbarSlot = empty + 36;
                phase = 5; phaseAge = client.player.age;
                return;
            }
        }
        if (slot<0) { Notifications.show("Server Items","Matching item not found",Notifications.Kind.WARN); return; }
        pendingKind=kind; targetSlot=slot; phase=2;
        if (kind==PLAST && (smart || smartPitch.get())) {
            restorePitch=client.player.getPitch();
            client.player.setPitch(pitchMode.is("Ground")?85.0F:0.0F); pitchChanged=true;
        }
    }

    private boolean hasInvisiblePlayerNearby(MinecraftClient client) {
        double r=dustRange.get(), r2=r*r;
        java.util.List<? extends PlayerEntity> players=client.world.getPlayers();
        for (int i=0;i<players.size();i++) {
            PlayerEntity p=players.get(i);
            if (p!=client.player && p.isInvisible() && client.player.squaredDistanceTo(p)<=r2) return true;
        }
        return false;
    }
    private int chooseSmartItem(MinecraftClient client) {
        ClientPlayerEntity player = client.player;
        PlayerEntity target = null;
        double nearest = 100.0D;
        for (PlayerEntity candidate : client.world.getPlayers()) {
            if (candidate == player || !candidate.isAlive() || candidate.isSpectator() || candidate.isCreative()) continue;
            double distance = candidate.squaredDistanceTo(player);
            if (distance < nearest) { nearest = distance; target = candidate; }
        }
        boolean hurt = player.hurtTime > 0;
        boolean healthDrop = false;
        if (lastHealthSampleAge != player.age) {
            healthDrop = player.getHealth() < lastHealthSample - 0.5F;
            lastHealthSample = player.getHealth();
            lastHealthSampleAge = player.age;
        }
        boolean debuffed = player.hasStatusEffect(StatusEffects.SLOWNESS)
                || player.hasStatusEffect(StatusEffects.WEAKNESS)
                || player.hasStatusEffect(StatusEffects.POISON)
                || player.hasStatusEffect(StatusEffects.WITHER)
                || player.hasStatusEffect(StatusEffects.BLINDNESS);
        double towardX = target == null ? 0.0D : target.getX() - player.getX();
        double towardZ = target == null ? 0.0D : target.getZ() - player.getZ();
        double pursuit = target == null ? 0.0D
                : player.getVelocity().x * towardX + player.getVelocity().z * towardZ;
        boolean close = nearest <= 20.25D;
        boolean closePlast = nearest <= Math.min(20.25D, enemyDistances[PLAST].get() * enemyDistances[PLAST].get());
        boolean closeAura = nearest <= Math.min(20.25D, enemyDistances[AURA].get() * enemyDistances[AURA].get());
        boolean closeFreeze = nearest <= Math.min(20.25D, enemyDistances[FREEZE].get() * enemyDistances[FREEZE].get());
        boolean inCombat = target != null && nearest <= 100.0D
                && (hurt || healthDrop || target.hurtTime > 0
                || (close && (pursuit > 0.02D || debuffed)));
        if (inCombat) {
            if (lastCombatActivityAge == Integer.MIN_VALUE || player.age - lastCombatActivityAge > 20)
                combatWindowActionUsed = false;
            lastCombatActivityAge = player.age;
            if (!combatWindowActionUsed) {
                if (target.getHealth() <= hpThresholds[TRAPKA].get()
                        && nearest <= enemyDistances[TRAPKA].get() * enemyDistances[TRAPKA].get()) {
                    double awayX = target.getX() - player.getX();
                    double awayZ = target.getZ() - player.getZ();
                    double dot = target.getVelocity().x * awayX + target.getVelocity().z * awayZ;
                    if (dot > 0.02D && ready(TRAPKA, player.age)) return TRAPKA;
                }
                if (closePlast && player.getHealth() <= hpThresholds[PLAST].get()
                        && ready(PLAST, player.age)) return PLAST;
                if (hurt && healthDrop && close
                        && nearest <= Math.min(20.25D, enemyDistances[DISORIENT].get() * enemyDistances[DISORIENT].get())
                        && player.getHealth() <= hpThresholds[DISORIENT].get()
                        && ready(DISORIENT, player.age)) return DISORIENT;
                if (hurt && healthDrop && close
                        && nearest <= Math.min(20.25D, enemyDistances[FIRE].get() * enemyDistances[FIRE].get())
                        && player.getHealth() <= hpThresholds[FIRE].get()
                        && ready(FIRE, player.age)) return FIRE;
                if (closeAura && (debuffed || pursuit > 0.02D) && ready(AURA, player.age)) return AURA;
                if (closeFreeze && (debuffed || pursuit > 0.02D) && ready(FREEZE, player.age)) return FREEZE;
            }
        } else if (lastCombatActivityAge != Integer.MIN_VALUE && player.age - lastCombatActivityAge > 20) {
            combatWindowActionUsed = false;
        }
        if (autoItems[DUST].get() && ready(DUST, player.age) && hasUnlitInvisibleNearby(client)) return DUST;
        return -1;
    }

    private boolean ready(int kind, int age) {
        return autoItems[kind].get() && age - lastAutoUseAge[kind] >= Math.max(1, cooldowns[kind].getInt() / 50);
    }

    private boolean hasUnlitInvisibleNearby(MinecraftClient client) {
        double range = enemyDistances[DUST].get();
        double rangeSquared = range * range;
        for (PlayerEntity candidate : client.world.getPlayers()) {
            if (candidate != client.player && candidate.isAlive() && candidate.isInvisible()
                    && !candidate.isGlowing() && client.player.squaredDistanceTo(candidate) <= rangeSquared) return true;
        }
        return false;
    }

    private int findBundle(MinecraftClient client, int kind) {
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = client.player.getInventory().getStack(slot);
            if (stack.isEmpty()) continue;
            Identifier id = Registries.ITEM.getId(stack.getItem());
            if (id == null || !(id.getPath().equals("bundle") || id.getPath().endsWith("_bundle"))) continue;
            BundleContentsComponent contents = stack.getOrDefault(DataComponentTypes.BUNDLE_CONTENTS, BundleContentsComponent.DEFAULT);
            for (ItemStack contained : contents.iterate()) if (matches(contained, kind)) return slot < 9 ? slot + 36 : slot;
        }
        return -1;
    }

    private static int findHotbar(MinecraftClient c,int kind) {
        for(int i=0;i<9;i++) if(matches(c.player.getInventory().getStack(i),kind)) return i;
        return -1;
    }
    private static int findInventory(MinecraftClient c,int kind) {
        for(int i=9;i<=35;i++) if(matches(c.player.getInventory().getStack(i),kind)) return i;
        return -1;
    }
    private static int emptyHotbar(MinecraftClient c) {
        for(int i=0;i<9;i++) if(c.player.getInventory().getStack(i).isEmpty()) return i;
        return -1;
    }
    private static boolean matches(ItemStack stack,int kind) {
        if(stack==null || stack.isEmpty()) return false;
        boolean base=switch(kind) {
            case TRAPKA -> stack.isOf(Items.NETHERITE_SCRAP);
            case PLAST -> stack.isOf(Items.DRIED_KELP);
            case DISORIENT -> stack.isOf(Items.ENDER_EYE);
            case DUST -> stack.isOf(Items.SUGAR);
            case FIRE -> stack.isOf(Items.FIRE_CHARGE);
            case AURA -> stack.isOf(Items.PHANTOM_MEMBRANE);
            case FREEZE -> stack.isOf(Items.SNOWBALL);
            default -> false;
        };
        if(!base) return false;
        if(matchesText(stack.getName(),kind)) return true;
        LoreComponent lore=stack.get(DataComponentTypes.LORE);
        if(lore==null) return false;
        for(Text line:lore.lines()) if(matchesText(line,kind)) return true;
        return false;
    }
    private static boolean matchesText(Text text,int kind) {
        String value=text.getString();
        String[] tokens=TOKENS[kind];
        for(String token:tokens) if(containsIgnoringFormatting(value,token)) return true;
        return false;
    }
    private static boolean containsIgnoringFormatting(String value,String token) {
        int vi=0, ti=0;
        while(vi<value.length()) {
            char c=value.charAt(vi++);
            if(c=='§' && vi<value.length()) { vi++; continue; }
            if(Character.toLowerCase(c)!=token.charAt(ti)) { ti=0; if(Character.toLowerCase(c)==token.charAt(0)) ti=1; }
            else ti++;
            if(ti==token.length()) return true;
        }
        return false;
    }
    private static boolean isPressed(long w,int key) {
        int button=KeySetting.mouseButtonForKey(key);
        return button>=0?GLFW.glfwGetMouseButton(w,button)==GLFW.GLFW_PRESS
                :key>=GLFW.GLFW_KEY_SPACE && GLFW.glfwGetKey(w,key)==GLFW.GLFW_PRESS;
    }
    private void resetEdges(){ for(int i=0;i<wasPressed.length;i++) wasPressed[i]=false; }
    private void clearPending(MinecraftClient client) {
        if(client!=null && client.player!=null && restoreSlot>=0
                && client.player.getInventory().selectedSlot!=restoreSlot) {
            if(client.world==lastWorld && client.player.isAlive() && !PanicModule.isPanicking()) {
                client.player.networkHandler.sendPacket(new UpdateSelectedSlotC2SPacket(restoreSlot));
            }
            client.player.getInventory().selectedSlot=restoreSlot;
        }
        if(pitchChanged && client!=null && client.player!=null) client.player.setPitch(restorePitch);
        pitchChanged=false; phase=0; targetSlot=-1; restoreSlot=-1; pendingKind=-1; phaseAge=-1;
        bundleSlot=-1; bundleHotbarSlot=-1;
    }
    @Override public void onDisable(){ clearPending(MinecraftClient.getInstance()); }
    @Override public void onWorldChange(){ clearPending(MinecraftClient.getInstance()); lastWorld=null; }
    @Override public void onShutdown(){ clearPending(MinecraftClient.getInstance()); }
}
