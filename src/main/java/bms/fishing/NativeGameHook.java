package bms.fishing;

import java.lang.reflect.Field;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.Player;
import net.momirealms.customfishing.api.BukkitCustomFishingPlugin;
import net.momirealms.customfishing.api.mechanic.action.ActionTrigger;
import net.momirealms.customfishing.api.mechanic.context.Context;
import net.momirealms.customfishing.api.mechanic.context.PlayerContextImpl;
import net.momirealms.customfishing.api.mechanic.effect.EffectModifier;
import net.momirealms.customfishing.api.mechanic.fishing.CustomFishingHook;
import net.momirealms.customfishing.api.mechanic.fishing.FishingGears;
import net.momirealms.customfishing.common.plugin.scheduler.SchedulerTask;
import net.momirealms.customfishing.common.util.Pair;
import org.bukkit.inventory.ItemStack;

/** Adapter for the supplied 2.3.28 game API. It never awards CF loot or removes the real Pyro hook. */
final class NativeGameHook extends CustomFishingHook {
    private static final Field HOOK_TASK;
    static {
        try {HOOK_TASK=CustomFishingHook.class.getDeclaredField("task");HOOK_TASK.setAccessible(true);}
        catch(ReflectiveOperationException e){throw new ExceptionInInitializerError(e);}
    }
    private Consumer<Boolean> callback;
    private boolean completed;

    private static final class GameOnlyGears extends FishingGears {
        GameOnlyGears(Context<Player> context){super(context);}
        @Override public void trigger(ActionTrigger trigger,Context<Player> context){}
        @Override public List<EffectModifier> effectModifiers(){return List.of();}
        @Override public List<Pair<String,ItemStack>> getItem(GearType type){return List.of();}
    }

    static NativeGameHook create(Player player,FishHook hook,Consumer<Boolean> callback) {
        Context<Player> context=new PlayerContextImpl(player,false);
        return new NativeGameHook(BukkitCustomFishingPlugin.getInstance(),hook,new GameOnlyGears(context),context,callback);
    }
    private NativeGameHook(BukkitCustomFishingPlugin plugin,FishHook hook,FishingGears gears,Context<Player> context,Consumer<Boolean> callback) {
        super(plugin,hook,gears,context);
        // The public hook constructor starts CF's loot/mechanics task. Cancel it before its first tick:
        // only the game's own animation/input task is allowed to run. Version pin protects this field access.
        try {SchedulerTask task=(SchedulerTask)HOOK_TASK.get(this);if(task!=null)task.cancel();}
        catch(IllegalAccessException e){throw new IllegalStateException("Unsupported CustomFishing hook adapter",e);}
        this.callback=callback;
    }
    @Override public void handleSuccessfulFishing(){complete(true);}
    @Override public void handleFailedFishing(){complete(false);}
    private void complete(boolean success){if(completed)return;completed=true;if(callback!=null)callback.accept(success);}
    @Override public void destroy(){} // AbstractGamingPlayer invokes this after its result; Pyro retains the hook.
    @Override public void stop(){} // CF has no registered ownership of this game-only hook.
}
