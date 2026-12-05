/*
 * Decompiled with CFR 0.152.
 */
package bms.fishing;

import bms.fishing.NativeGameHook;
import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.momirealms.customfishing.api.BukkitCustomFishingPlugin;
import net.momirealms.customfishing.api.mechanic.effect.Effect;
import net.momirealms.customfishing.api.mechanic.fishing.CustomFishingHook;
import net.momirealms.customfishing.api.mechanic.game.Game;
import net.momirealms.customfishing.api.mechanic.game.GamingPlayer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FishHook;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public final class BMSFishingMinigame
extends JavaPlugin
implements Listener {
    private final Map<UUID, Session> sessions = new HashMap<UUID, Session>();
    private long wins;
    private long losses;
    private final List<Game> games = new ArrayList<Game>();
    private final Map<UUID, String> previousGames = new HashMap<UUID, String>();
    private boolean ready;

    @EventHandler(priority=EventPriority.MONITOR)
    public void completedCatch(PlayerFishEvent playerFishEvent) {
        Session session = this.sessions.get(playerFishEvent.getPlayer().getUniqueId());
        if (session != null && session.phase == Phase.REELING && session.claimed && session.hook.getUniqueId().equals(playerFishEvent.getHook().getUniqueId()) && playerFishEvent.getState() == PlayerFishEvent.State.CAUGHT_FISH) {
            session.awarded = !playerFishEvent.isCancelled();
        }
    }

    public void onEnable() {
        this.saveDefaultConfig();
        Bukkit.getPluginManager().registerEvents((Listener)this, (Plugin)this);
        Bukkit.getScheduler().runTaskTimer((Plugin)this, this::tick, 1L, 1L);
        Bukkit.getScheduler().runTaskLater((Plugin)this, () -> {
            try {
                this.validateSettings();
                this.getLogger().info("Configured native fishing games ready; PyroFishingPro retains all catch rewards.");
            }
            catch (RuntimeException runtimeException) {
                this.getLogger().log(Level.SEVERE, "Fishing games unavailable; rod catches remain blocked until repaired and reloaded", runtimeException);
            }
        }, 20L);
    }

    void validateSettings() {
        this.ready = false;
        if (!Bukkit.getPluginManager().getPlugin("CustomFishing").getPluginMeta().getVersion().equals("2.3.28")) {
            throw new IllegalStateException("Game-only adapter requires CustomFishing 2.3.28");
        }
        ArrayList<Game> arrayList = new ArrayList<Game>();
        for (String string : new LinkedHashSet(this.getConfig().getStringList("games"))) {
            arrayList.add((Game)BukkitCustomFishingPlugin.getInstance().getGameManager().getGame(string).orElseThrow(() -> new IllegalStateException("Missing configured minigame: " + string)));
        }
        if (arrayList.isEmpty()) {
            throw new IllegalStateException("At least one minigame must be configured");
        }
        this.games.clear();
        this.games.addAll(arrayList);
        this.ready = true;
    }

    public void onDisable() {
        for (Session session : new ArrayList<Session>(this.sessions.values())) {
            this.finish(session, false, false);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void fish(PlayerFishEvent playerFishEvent) {
        if (!this.ready) {
            if (playerFishEvent.getState() == PlayerFishEvent.State.BITE || playerFishEvent.getState() == PlayerFishEvent.State.CAUGHT_FISH) {
                playerFishEvent.setCancelled(true);
                playerFishEvent.setExpToDrop(0);
            }
            return;
        }
        Session session = this.sessions.get(playerFishEvent.getPlayer().getUniqueId());
        if (session != null && !session.hook.getUniqueId().equals(playerFishEvent.getHook().getUniqueId())) {
            playerFishEvent.setCancelled(true);
            playerFishEvent.setExpToDrop(0);
            return;
        }
        if (playerFishEvent.getState() == PlayerFishEvent.State.CAUGHT_FISH) {
            if (session != null && session.phase == Phase.REELING && !session.claimed && !playerFishEvent.isCancelled()) {
                session.claimed = true;
                return;
            }
            if (playerFishEvent.isCancelled()) {
                return;
            }
            playerFishEvent.setCancelled(true);
            playerFishEvent.setExpToDrop(0);
            if (session == null) {
                this.start(playerFishEvent);
            }
            return;
        }
        if (playerFishEvent.getState() == PlayerFishEvent.State.BITE) {
            if (playerFishEvent.isCancelled()) {
                return;
            }
            if (session != null && session.phase == Phase.WAITING_BITE) {
                session.phase = Phase.REELING;
                Bukkit.getScheduler().runTaskLater((Plugin)this, () -> this.reel(session), 1L);
            } else {
                playerFishEvent.setCancelled(true);
                if (session == null) {
                    this.start(playerFishEvent);
                }
            }
            return;
        }
        if (session != null) {
            if (session.phase == Phase.REELING && playerFishEvent.getState() == PlayerFishEvent.State.REEL_IN) {
                return;
            }
            playerFishEvent.setCancelled(true);
            playerFishEvent.setExpToDrop(0);
            if (playerFishEvent.getState() == PlayerFishEvent.State.IN_GROUND || playerFishEvent.getState() == PlayerFishEvent.State.CAUGHT_ENTITY) {
                this.finish(session, false, true);
            }
        }
    }

    void start(PlayerFishEvent playerFishEvent) {
        Player player = playerFishEvent.getPlayer();
        EquipmentSlot equipmentSlot = playerFishEvent.getHand();
        if (equipmentSlot == null) {
            EquipmentSlot equipmentSlot2 = equipmentSlot = player.getInventory().getItemInMainHand().getType() == Material.FISHING_ROD ? EquipmentSlot.HAND : EquipmentSlot.OFF_HAND;
        }
        if (player.getInventory().getItem(equipmentSlot).getType() != Material.FISHING_ROD) {
            playerFishEvent.getHook().remove();
            return;
        }
        Session session = new Session(player, playerFishEvent.getHook(), equipmentSlot);
        this.sessions.put(player.getUniqueId(), session);
        List<Game> list = this.games.stream().filter(game -> !game.id().equals(this.previousGames.get(player.getUniqueId()))).toList();
        if (list.isEmpty()) {
            list = List.copyOf(this.games);
        }
        Game game2 = list.get(ThreadLocalRandom.current().nextInt(list.size()));
        this.previousGames.put(player.getUniqueId(), game2.id());
        try {
            session.game = game2.start((CustomFishingHook)NativeGameHook.create(player, session.hook, bl -> this.gameResult(session, (boolean)bl)), Effect.newInstance());
        }
        catch (RuntimeException runtimeException) {
            this.getLogger().log(Level.SEVERE, "Could not start native fishing game", runtimeException);
            this.finish(session, false, true);
        }
    }

    boolean valid(Session session) {
        return session.player.isOnline() && !session.player.isDead() && session.hook.isValid() && session.player.getWorld().equals((Object)session.hook.getWorld()) && session.player.getLocation().distanceSquared(session.hook.getLocation()) <= 1024.0 && (session.hand != EquipmentSlot.HAND || session.player.getInventory().getHeldItemSlot() == session.slot) && session.player.getInventory().getItem(session.hand).isSimilar(session.rod);
    }

    void tick() {
        for (Session session : new ArrayList<Session>(this.sessions.values())) {
            if (!this.valid(session)) {
                this.finish(session, session.awarded, true);
                continue;
            }
            if (session.phase != Phase.GAME) {
                if (++session.finishTicks <= 80) continue;
                this.finish(session, false, true);
                continue;
            }
            if (++session.finishTicks <= 500) continue;
            this.finish(session, false, true);
        }
    }

    void gameResult(Session session, boolean bl) {
        if (this.sessions.get(session.player.getUniqueId()) != session || session.phase != Phase.GAME) {
            return;
        }
        if (!bl || !this.valid(session)) {
            this.finish(session, false, true);
            return;
        }
        session.phase = Phase.WAITING_BITE;
        session.finishTicks = 0;
        session.hook.setWaitTime(0);
        session.hook.setTimeUntilBite(1);
    }

    void reel(Session session) {
        if (this.sessions.get(session.player.getUniqueId()) != session || session.phase != Phase.REELING) {
            return;
        }
        if (!this.valid(session)) {
            this.finish(session, session.awarded, true);
            return;
        }
        try {
            int n = session.hook.retrieve(session.hand);
            if (n > 0) {
                ItemStack itemStack = session.player.getInventory().getItem(session.hand);
                session.player.getInventory().setItem(session.hand, itemStack.damage(n, (LivingEntity)session.player));
            }
            this.finish(session, session.awarded, true);
        }
        catch (RuntimeException runtimeException) {
            this.getLogger().log(Level.WARNING, "Could not finish approved fishing catch", runtimeException);
            this.finish(session, false, true);
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    void finish(Session session, boolean bl, boolean bl2) {
        if (!this.sessions.remove(session.player.getUniqueId(), session)) {
            return;
        }
        session.phase = Phase.DONE;
        try {
            if (session.game != null) {
                session.game.destroy();
            }
        }
        catch (RuntimeException runtimeException) {
            this.getLogger().log(Level.WARNING, "Could not clear fishing game display", runtimeException);
        }
        finally {
            if (session.player.isOnline()) {
                session.player.hideEntity((Plugin)this, (Entity)session.hook);
            }
            session.hook.remove();
        }
        if (bl) {
            ++this.wins;
        } else {
            ++this.losses;
        }
        if (bl2 && session.player.isOnline()) {
            session.player.sendActionBar((Component)Component.text((String)(bl ? "Catch complete!" : "The fish escaped. Cast again to try."), (TextColor)(bl ? NamedTextColor.GREEN : NamedTextColor.RED)));
            session.player.playSound(session.player.getLocation(), bl ? Sound.ENTITY_EXPERIENCE_ORB_PICKUP : Sound.ENTITY_FISHING_BOBBER_RETRIEVE, 0.5f, 1.0f);
        }
    }

    @EventHandler(priority=EventPriority.LOWEST)
    public void interact(PlayerInteractEvent playerInteractEvent) {
        Session session = this.sessions.get(playerInteractEvent.getPlayer().getUniqueId());
        if (session == null || session.phase != Phase.GAME || session.game == null) {
            return;
        }
        if (playerInteractEvent.getHand() != null && playerInteractEvent.getHand() != session.hand) {
            return;
        }
        playerInteractEvent.setCancelled(true);
        if (playerInteractEvent.getAction() == Action.LEFT_CLICK_AIR || playerInteractEvent.getAction() == Action.LEFT_CLICK_BLOCK) {
            session.game.handleLeftClick();
        } else if (playerInteractEvent.getAction() == Action.RIGHT_CLICK_AIR || playerInteractEvent.getAction() == Action.RIGHT_CLICK_BLOCK) {
            session.game.handleRightClick();
        }
    }

    @EventHandler
    public void sneak(PlayerToggleSneakEvent playerToggleSneakEvent) {
        Session session = this.sessions.get(playerToggleSneakEvent.getPlayer().getUniqueId());
        if (session != null && session.phase == Phase.GAME && session.game != null && playerToggleSneakEvent.isSneaking()) {
            session.game.handleSneak();
        }
    }

    @EventHandler
    public void jump(PlayerJumpEvent playerJumpEvent) {
        Session session = this.sessions.get(playerJumpEvent.getPlayer().getUniqueId());
        if (session != null && session.phase == Phase.GAME && session.game != null) {
            session.game.handleJump();
        }
    }

    @EventHandler
    public void swap(PlayerSwapHandItemsEvent playerSwapHandItemsEvent) {
        Session session = this.sessions.get(playerSwapHandItemsEvent.getPlayer().getUniqueId());
        if (session != null) {
            playerSwapHandItemsEvent.setCancelled(true);
            if (session.phase == Phase.GAME && session.game != null) {
                session.game.handleSwapHand();
            }
        }
    }

    @EventHandler
    public void quit(PlayerQuitEvent playerQuitEvent) {
        Session session = this.sessions.get(playerQuitEvent.getPlayer().getUniqueId());
        if (session != null) {
            this.finish(session, false, false);
        }
        this.previousGames.remove(playerQuitEvent.getPlayer().getUniqueId());
    }

    @EventHandler
    public void death(PlayerDeathEvent playerDeathEvent) {
        Session session = this.sessions.get(playerDeathEvent.getPlayer().getUniqueId());
        if (session != null) {
            this.finish(session, false, false);
        }
    }

    @EventHandler
    public void changedWorld(PlayerChangedWorldEvent playerChangedWorldEvent) {
        Session session = this.sessions.get(playerChangedWorldEvent.getPlayer().getUniqueId());
        if (session != null) {
            this.finish(session, false, true);
        }
    }

    public boolean onCommand(CommandSender commandSender, Command command, String string, String[] stringArray) {
        if (!commandSender.hasPermission("bms.fishing.minigame.admin")) {
            return true;
        }
        if (stringArray.length > 0 && stringArray[0].equalsIgnoreCase("reload")) {
            this.reloadConfig();
            try {
                this.validateSettings();
            }
            catch (RuntimeException runtimeException) {
                commandSender.sendMessage("Invalid game settings: " + runtimeException.getMessage());
                return true;
            }
        }
        commandSender.sendMessage("BMS fishing minigame: active=" + this.sessions.size() + " wins=" + this.wins + " failed=" + this.losses + "; every rod catch requires a pass.");
        return true;
    }

    static final class Session {
        final Player player;
        final FishHook hook;
        final EquipmentSlot hand;
        final int slot;
        final ItemStack rod;
        GamingPlayer game;
        Phase phase = Phase.GAME;
        int finishTicks;
        boolean claimed;
        boolean awarded;

        Session(Player player, FishHook fishHook, EquipmentSlot equipmentSlot) {
            this.player = player;
            this.hook = fishHook;
            this.hand = equipmentSlot;
            this.slot = player.getInventory().getHeldItemSlot();
            this.rod = player.getInventory().getItem(equipmentSlot).clone();
        }
    }

    static enum Phase {
        GAME,
        WAITING_BITE,
        REELING,
        DONE;

    }
}

