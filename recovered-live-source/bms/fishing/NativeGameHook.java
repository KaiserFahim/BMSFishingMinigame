/*
 * Decompiled with CFR 0.152.
 */
package bms.fishing;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Consumer;
import net.momirealms.customfishing.api.BukkitCustomFishingPlugin;
import net.momirealms.customfishing.api.mechanic.action.ActionTrigger;
import net.momirealms.customfishing.api.mechanic.context.Context;
import net.momirealms.customfishing.api.mechanic.context.PlayerContextImpl;
import net.momirealms.customfishing.api.mechanic.effect.EffectModifier;
import net.momirealms.customfishing.api.mechanic.fishing.CustomFishingHook;
import net.momirealms.customfishing.api.mechanic.fishing.FishingGears;
import net.momirealms.customfishing.common.plugin.scheduler.SchedulerTask;
import net.momirealms.customfishing.common.util.Pair;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

final class NativeGameHook
extends CustomFishingHook {
    private static final Field HOOK_TASK;
    private Consumer<Boolean> callback;
    private boolean completed;

    static NativeGameHook create(Player player, FishHook fishHook, Consumer<Boolean> consumer) {
        PlayerContextImpl playerContextImpl = new PlayerContextImpl(player, false);
        return new NativeGameHook(BukkitCustomFishingPlugin.getInstance(), fishHook, new GameOnlyGears((Context<Player>)playerContextImpl), (Context<Player>)playerContextImpl, consumer);
    }

    private NativeGameHook(BukkitCustomFishingPlugin bukkitCustomFishingPlugin, FishHook fishHook, FishingGears fishingGears, Context<Player> context, Consumer<Boolean> consumer) {
        super(bukkitCustomFishingPlugin, fishHook, fishingGears, context);
        try {
            SchedulerTask schedulerTask = (SchedulerTask)HOOK_TASK.get((Object)this);
            if (schedulerTask != null) {
                schedulerTask.cancel();
            }
        }
        catch (IllegalAccessException illegalAccessException) {
            throw new IllegalStateException("Unsupported CustomFishing hook adapter", illegalAccessException);
        }
        this.callback = consumer;
    }

    public void handleSuccessfulFishing() {
        this.complete(true);
    }

    public void handleFailedFishing() {
        this.complete(false);
    }

    private void complete(boolean bl) {
        if (this.completed) {
            return;
        }
        this.completed = true;
        if (this.callback != null) {
            this.callback.accept(bl);
        }
    }

    public void destroy() {
    }

    public void stop() {
    }

    static {
        try {
            HOOK_TASK = CustomFishingHook.class.getDeclaredField("task");
            HOOK_TASK.setAccessible(true);
        }
        catch (ReflectiveOperationException reflectiveOperationException) {
            throw new ExceptionInInitializerError(reflectiveOperationException);
        }
    }

    private static final class GameOnlyGears
    extends FishingGears {
        GameOnlyGears(Context<Player> context) {
            super(context);
        }

        public void trigger(ActionTrigger actionTrigger, Context<Player> context) {
        }

        public List<EffectModifier> effectModifiers() {
            return List.of();
        }

        public List<Pair<String, ItemStack>> getItem(FishingGears.GearType gearType) {
            return List.of();
        }
    }
}

