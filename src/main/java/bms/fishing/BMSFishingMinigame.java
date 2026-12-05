package bms.fishing;

import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.boss.*;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.player.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.event.block.Action;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import net.momirealms.customfishing.api.BukkitCustomFishingPlugin;
import net.momirealms.customfishing.api.mechanic.effect.Effect;
import net.momirealms.customfishing.api.mechanic.game.Game;
import net.momirealms.customfishing.api.mechanic.game.GamingPlayer;

public final class BMSFishingMinigame extends JavaPlugin implements Listener {
    enum Phase { GAME, WAITING_BITE, REELING, DONE }
    static final class Session {
        final Player player; final FishHook hook; final EquipmentSlot hand; final int slot;
        final ItemStack rod; GamingPlayer game;
        Phase phase=Phase.GAME; int finishTicks; boolean claimed, awarded;
        Session(Player p,FishHook h,EquipmentSlot hand) {
            player=p;hook=h;this.hand=hand;
            slot=p.getInventory().getHeldItemSlot();rod=p.getInventory().getItem(hand).clone();
        }
    }

    @EventHandler(priority=EventPriority.MONITOR)
    public void completedCatch(PlayerFishEvent event) {
        Session s=sessions.get(event.getPlayer().getUniqueId());
        if(s!=null && s.phase==Phase.REELING && s.claimed
            &&s.hook.getUniqueId().equals(event.getHook().getUniqueId())
            &&event.getState()==PlayerFishEvent.State.CAUGHT_FISH)
            s.awarded=!event.isCancelled();
    }
    private final Map<UUID,Session> sessions=new HashMap<>();
    private long wins, losses;
    private final List<Game> games=new ArrayList<>();
    private final Map<UUID,String> previousGames=new HashMap<>();
    private boolean ready;

    @Override public void onEnable() {
        saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents(this,this);
        Bukkit.getScheduler().runTaskTimer(this,this::tick,1,1);
        // CustomFishing finishes its content registry in a delayed initialization task.
        Bukkit.getScheduler().runTaskLater(this,()->{
            try {validateSettings();getLogger().info("Configured native fishing games ready; PyroFishingPro retains all catch rewards.");}
            catch(RuntimeException e){getLogger().log(java.util.logging.Level.SEVERE,"Fishing games unavailable; rod catches remain blocked until repaired and reloaded",e);}
        },20);
    }
    void validateSettings(){
        ready=false;
        if(!Bukkit.getPluginManager().getPlugin("CustomFishing").getPluginMeta().getVersion().equals("2.3.28"))
            throw new IllegalStateException("Game-only adapter requires CustomFishing 2.3.28");
        List<Game> loaded=new ArrayList<>();
        for(String id:new LinkedHashSet<>(getConfig().getStringList("games"))) loaded.add(BukkitCustomFishingPlugin.getInstance().getGameManager().getGame(id)
            .orElseThrow(()->new IllegalStateException("Missing configured minigame: "+id)));
        if(loaded.isEmpty())throw new IllegalStateException("At least one minigame must be configured");
        games.clear();games.addAll(loaded);ready=true;
    }
    @Override public void onDisable(){for(Session s:new ArrayList<>(sessions.values()))finish(s,false,false);}

    @EventHandler(priority=EventPriority.LOWEST)
    public void fish(PlayerFishEvent event) {
        if(!ready){if(event.getState()==PlayerFishEvent.State.BITE||event.getState()==PlayerFishEvent.State.CAUGHT_FISH){event.setCancelled(true);event.setExpToDrop(0);}return;}
        Session s=sessions.get(event.getPlayer().getUniqueId());
        if (s!=null && !s.hook.getUniqueId().equals(event.getHook().getUniqueId())) {
            event.setCancelled(true);event.setExpToDrop(0);return;
        }
        if (event.getState()==PlayerFishEvent.State.CAUGHT_FISH) {
            if (s!=null && s.phase==Phase.REELING && !s.claimed && !event.isCancelled()) {
                s.claimed=true;return; // One real, native catch is permitted for this completed session.
            }
            if (event.isCancelled()) return;
            event.setCancelled(true);event.setExpToDrop(0);
            if(s==null)start(event); // Defensive gate for hooks already biting when the plugin was enabled.
            return;
        }
        if (event.getState()==PlayerFishEvent.State.BITE) {
            if (event.isCancelled()) return;
            if(s!=null && s.phase==Phase.WAITING_BITE) {
                s.phase=Phase.REELING;
                // Allow the real bite to settle before the approved native retrieval.
                Bukkit.getScheduler().runTaskLater(this,()->reel(s),1);
            } else {
                event.setCancelled(true);
                if(s==null)start(event);
            }
            return;
        }
        if(s!=null) {
            // An active challenge cannot be bypassed by spam-clicking, recasting or retracting early.
            if(s.phase==Phase.REELING && event.getState()==PlayerFishEvent.State.REEL_IN)return;
            event.setCancelled(true);event.setExpToDrop(0);
            if(event.getState()==PlayerFishEvent.State.IN_GROUND || event.getState()==PlayerFishEvent.State.CAUGHT_ENTITY)
                finish(s,false,true);
        }
    }

    void start(PlayerFishEvent event) {
        Player p=event.getPlayer();
        EquipmentSlot hand=event.getHand();
        if(hand==null)hand=p.getInventory().getItemInMainHand().getType()==Material.FISHING_ROD?EquipmentSlot.HAND:EquipmentSlot.OFF_HAND;
        if(p.getInventory().getItem(hand).getType()!=Material.FISHING_ROD){event.getHook().remove();return;}
        Session s=new Session(p,event.getHook(),hand);
        sessions.put(p.getUniqueId(),s);
        List<Game> pool=games.stream().filter(g->!g.id().equals(previousGames.get(p.getUniqueId()))).toList();
        if(pool.isEmpty())pool=List.copyOf(games);
        Game game=pool.get(ThreadLocalRandom.current().nextInt(pool.size()));previousGames.put(p.getUniqueId(),game.id());
        try {s.game=game.start(NativeGameHook.create(p,s.hook,result->gameResult(s,result)),Effect.newInstance());}
        catch(RuntimeException error){getLogger().log(java.util.logging.Level.SEVERE,"Could not start native fishing game",error);finish(s,false,true);}
    }
    boolean valid(Session s) {
        return s.player.isOnline()&&!s.player.isDead()&&s.hook.isValid()
            &&s.player.getWorld().equals(s.hook.getWorld())
            &&s.player.getLocation().distanceSquared(s.hook.getLocation())<=1024
            &&(s.hand!=EquipmentSlot.HAND||s.player.getInventory().getHeldItemSlot()==s.slot)
            &&s.player.getInventory().getItem(s.hand).isSimilar(s.rod);
    }
    void tick() {
        for(Session s:new ArrayList<>(sessions.values())) {
            if(!valid(s)){finish(s,s.awarded,true);continue;}
            if(s.phase!=Phase.GAME){if(++s.finishTicks>80)finish(s,false,true);continue;}
            if(++s.finishTicks>500)finish(s,false,true); // Cleanup if a game provider fails to return a result.
        }
    }
    void gameResult(Session s,boolean success){
        if(sessions.get(s.player.getUniqueId())!=s||s.phase!=Phase.GAME)return;
        if(!success||!valid(s)){finish(s,false,true);return;}
        s.phase=Phase.WAITING_BITE;s.finishTicks=0;
        s.hook.setWaitTime(0);s.hook.setTimeUntilBite(1);
    }
    void reel(Session s) {
        if(sessions.get(s.player.getUniqueId())!=s||s.phase!=Phase.REELING)return;
        if(!valid(s)){finish(s,s.awarded,true);return;}
        try {
            int damage=s.hook.retrieve(s.hand);
            if(damage>0) {
                ItemStack current=s.player.getInventory().getItem(s.hand);
                s.player.getInventory().setItem(s.hand,current.damage(damage,s.player));
            }
            finish(s,s.awarded,true);
        } catch(RuntimeException error) {
            getLogger().log(java.util.logging.Level.WARNING,"Could not finish approved fishing catch",error);
            finish(s,false,true);
        }
    }
    void finish(Session s,boolean success,boolean notify) {
        if(!sessions.remove(s.player.getUniqueId(),s))return;
        s.phase=Phase.DONE;
        try {if(s.game!=null)s.game.destroy();}
        catch(RuntimeException error){getLogger().log(java.util.logging.Level.WARNING,"Could not clear fishing game display",error);}
        finally {
            // Send removal to the owner immediately, including after a cancelled rod interaction.
            if(s.player.isOnline())s.player.hideEntity(this,s.hook);
            s.hook.remove();
        }
        if(success)wins++;else losses++;
        if(notify&&s.player.isOnline()) {
            s.player.sendActionBar(Component.text(success?"Catch complete!":"The fish escaped. Cast again to try.",success?NamedTextColor.GREEN:NamedTextColor.RED));
            s.player.playSound(s.player.getLocation(),success?Sound.ENTITY_EXPERIENCE_ORB_PICKUP:Sound.ENTITY_FISHING_BOBBER_RETRIEVE,.5f,1);
        }
    }
    @EventHandler(priority=EventPriority.LOWEST)
    public void interact(PlayerInteractEvent e){
        Session s=sessions.get(e.getPlayer().getUniqueId());if(s==null||s.phase!=Phase.GAME||s.game==null)return;
        if(e.getHand()!=null&&e.getHand()!=s.hand)return;
        e.setCancelled(true);
        if(e.getAction()==Action.LEFT_CLICK_AIR||e.getAction()==Action.LEFT_CLICK_BLOCK)s.game.handleLeftClick();
        else if(e.getAction()==Action.RIGHT_CLICK_AIR||e.getAction()==Action.RIGHT_CLICK_BLOCK)s.game.handleRightClick();
    }
    @EventHandler public void sneak(PlayerToggleSneakEvent e){Session s=sessions.get(e.getPlayer().getUniqueId());if(s!=null&&s.phase==Phase.GAME&&s.game!=null&&e.isSneaking())s.game.handleSneak();}
    @EventHandler public void jump(PlayerJumpEvent e){Session s=sessions.get(e.getPlayer().getUniqueId());if(s!=null&&s.phase==Phase.GAME&&s.game!=null)s.game.handleJump();}
    @EventHandler public void swap(PlayerSwapHandItemsEvent e){Session s=sessions.get(e.getPlayer().getUniqueId());if(s!=null){e.setCancelled(true);if(s.phase==Phase.GAME&&s.game!=null)s.game.handleSwapHand();}}
    @EventHandler public void quit(PlayerQuitEvent e){Session s=sessions.get(e.getPlayer().getUniqueId());if(s!=null)finish(s,false,false);previousGames.remove(e.getPlayer().getUniqueId());}
    @EventHandler public void death(PlayerDeathEvent e){Session s=sessions.get(e.getPlayer().getUniqueId());if(s!=null)finish(s,false,false);}
    @EventHandler public void changedWorld(PlayerChangedWorldEvent e){Session s=sessions.get(e.getPlayer().getUniqueId());if(s!=null)finish(s,false,true);}
    @Override public boolean onCommand(CommandSender sender,Command command,String label,String[] args) {
        if(!sender.hasPermission("bms.fishing.minigame.admin"))return true;
        if(args.length>0&&args[0].equalsIgnoreCase("reload")) {
            reloadConfig();try{validateSettings();}catch(RuntimeException e){sender.sendMessage("Invalid game settings: "+e.getMessage());return true;}
        }
        sender.sendMessage("BMS fishing minigame: active="+sessions.size()+" wins="+wins+" failed="+losses+"; every rod catch requires a pass.");
        return true;
    }
}
