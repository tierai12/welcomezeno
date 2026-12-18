package id.zeno.welcome;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.title.Title;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class ZenoWelcome extends JavaPlugin implements Listener {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    /** players waiting for their resource pack: uuid -> isNew */
    private final Map<UUID, Boolean> pending = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("ZenoWelcome enabled.");
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        boolean isNew = !player.hasPlayedBefore();

        if (isNew && getConfig().getBoolean("messages.broadcast-new-enabled", true)) {
            var msg = MM.deserialize(getConfig().getString("messages.broadcast-new", ""),
                    Placeholder.unparsed("player", player.getName()));
            getServer().broadcast(msg);
        }

        String url = getConfig().getString("resource-pack.url", "");
        if (url != null && !url.isBlank()) {
            pending.put(player.getUniqueId(), isNew);
            player.setResourcePack(url, getConfig().getString("resource-pack.sha1", ""));

            // Fallback if the pack status never arrives
            long wait = getConfig().getLong("resource-pack.wait-seconds", 10) * 20L;
            getServer().getScheduler().runTaskLater(this, () -> start(player.getUniqueId()), wait);
        } else {
            long delay = getConfig().getLong("start-delay-ticks", 40);
            getServer().getScheduler().runTaskLater(this, () -> play(player, isNew), delay);
        }
    }

    @EventHandler
    public void onPack(PlayerResourcePackStatusEvent event) {
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED, DECLINED, FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL, DISCARDED ->
                    start(event.getPlayer().getUniqueId());
            default -> { } // ACCEPTED / DOWNLOADED: keep waiting
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        pending.remove(event.getPlayer().getUniqueId());
    }

    private void start(UUID id) {
        Boolean isNew = pending.remove(id);
        if (isNew == null) return; // already played
        Player p = getServer().getPlayer(id);
        if (p != null && p.isOnline()) {
            getServer().getScheduler().runTaskLater(this, () -> play(p, isNew), 10L);
        }
    }

    /** Plays the voice, title and animation. */
    public void play(Player player, boolean isNew) {
        if (!player.isOnline()) return;

        String path = isNew ? "sounds.new-player" : "sounds.returning-player";
        String soundKey = getConfig().getString(path, "zeno:welcome_new");
        player.playSound(net.kyori.adventure.sound.Sound.sound(
                Key.key(soundKey), net.kyori.adventure.sound.Sound.Source.MASTER, 1.0f, 1.0f));

        String t = getConfig().getString(isNew ? "messages.new-title" : "messages.back-title", "");
        String s = getConfig().getString(isNew ? "messages.new-subtitle" : "messages.back-subtitle", "");
        player.showTitle(Title.title(MM.deserialize(t), MM.deserialize(s),
                Title.Times.times(Duration.ofMillis(500), Duration.ofSeconds(4), Duration.ofSeconds(1))));

        new WelcomeAnimation(this, player, isNew).runTaskTimer(this, 0L, 1L);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!sender.hasPermission("zenowelcome.admin")) return true;
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            sender.sendMessage("ZenoWelcome reloaded.");
            return true;
        }
        if (args.length >= 2 && args[0].equalsIgnoreCase("test") && sender instanceof Player p) {
            play(p, args[1].equalsIgnoreCase("new"));
            return true;
        }
        sender.sendMessage("/zenowelcome <reload | test new | test back>");
        return true;
    }
}
