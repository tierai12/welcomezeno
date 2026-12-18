package id.zeno.welcome;

import org.bukkit.Color;
import org.bukkit.FireworkEffect;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/** Icy blue helix + lightning + burst animation around the player (~5 seconds). */
public class WelcomeAnimation extends BukkitRunnable {

    private static final Color ICE = Color.fromRGB(120, 200, 255);
    private static final Color PALE = Color.fromRGB(225, 247, 255);
    private static final Particle.DustOptions DUST_ICE = new Particle.DustOptions(ICE, 1.4f);
    private static final Particle.DustOptions DUST_PALE = new Particle.DustOptions(PALE, 1.1f);

    private final Plugin plugin;
    private final Player player;
    private final boolean isNew;
    private final int duration;
    private int tick = 0;

    public WelcomeAnimation(Plugin plugin, Player player, boolean isNew) {
        this.plugin = plugin;
        this.player = player;
        this.isNew = isNew;
        this.duration = isNew ? 120 : 90;
    }

    @Override
    public void run() {
        if (!player.isOnline() || tick > duration) {
            cancel();
            return;
        }
        Location base = player.getLocation();
        World w = base.getWorld();

        helix(w, base);

        // expanding ice ring on the ground
        if (tick % 8 == 0) ring(w, base, 0.5 + (tick % 40) * 0.12);

        // lightning strikes (visual only, no fire/damage)
        if (tick == 10 || tick == 45 || (isNew && tick == 80)) {
            Location strike = base.clone().add(
                    ThreadLocalRandom.current().nextDouble(-5, 5), 0,
                    ThreadLocalRandom.current().nextDouble(-5, 5));
            strike.setY(w.getHighestBlockYAt(strike) + 1);
            w.strikeLightningEffect(strike);
            bolt(w, base.clone().add(0, 0.2, 0));
            w.spawnParticle(Particle.ELECTRIC_SPARK, base.clone().add(0, 1, 0), 60, 0.8, 1, 0.8, 0.3);
            player.playSound(base, Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 1f, 1.4f);
        }

        // grand finale burst
        if (tick == duration - 20) {
            finale(w, base);
        }

        // gentle ambient sparkle
        if (tick % 3 == 0) {
            w.spawnParticle(Particle.SNOWFLAKE, base.clone().add(0, 1.2, 0), 8, 1.2, 1.2, 1.2, 0.01);
        }
        tick++;
    }

    private void helix(World w, Location base) {
        double progress = (double) tick / duration;
        double y = progress * 3.2;
        double radius = 1.3 - progress * 0.5;
        for (int strand = 0; strand < 3; strand++) {
            double angle = tick * 0.45 + strand * (Math.PI * 2 / 3);
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            Location l = base.clone().add(x, y, z);
            w.spawnParticle(Particle.DUST, l, 2, 0.03, 0.03, 0.03, 0, DUST_ICE);
            w.spawnParticle(Particle.END_ROD, l, 1, 0, 0, 0, 0);
            Location opp = base.clone().add(-x, 3.2 - y, -z);
            w.spawnParticle(Particle.DUST, opp, 2, 0.03, 0.03, 0.03, 0, DUST_PALE);
        }
    }

    private void ring(World w, Location center, double radius) {
        for (int i = 0; i < 40; i++) {
            double a = i * (Math.PI * 2 / 40);
            Location l = center.clone().add(Math.cos(a) * radius, 0.1, Math.sin(a) * radius);
            w.spawnParticle(Particle.DUST, l, 1, 0, 0, 0, 0, DUST_ICE);
            w.spawnParticle(Particle.SNOWFLAKE, l, 1, 0, 0.05, 0, 0.02);
        }
    }

    /** Jagged zigzag bolt of electric particles from the sky down to the player. */
    private void bolt(World w, Location target) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Location cur = target.clone().add(r.nextDouble(-2, 2), 18, r.nextDouble(-2, 2));
        while (cur.getY() > target.getY()) {
            Vector step = target.toVector().subtract(cur.toVector()).normalize().multiply(0.6);
            step.add(new Vector(r.nextDouble(-0.4, 0.4), 0, r.nextDouble(-0.4, 0.4)));
            for (int i = 0; i < 3; i++) {
                cur.add(step.clone().multiply(0.33));
                w.spawnParticle(Particle.ELECTRIC_SPARK, cur, 2, 0.02, 0.02, 0.02, 0);
                w.spawnParticle(Particle.DUST, cur, 1, 0, 0, 0, 0, DUST_PALE);
            }
        }
    }

    private void finale(World w, Location base) {
        Location c = base.clone().add(0, 1, 0);
        w.spawnParticle(Particle.END_ROD, c, 120, 0.3, 0.3, 0.3, 0.35);
        w.spawnParticle(Particle.SNOWFLAKE, c, 150, 0.5, 0.5, 0.5, 0.25);
        w.spawnParticle(Particle.ELECTRIC_SPARK, c, 100, 0.4, 0.6, 0.4, 0.5);
        w.spawnParticle(Particle.FLASH, c, 1, 0, 0, 0, 0, Color.WHITE);
        player.playSound(base, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 1.3f);
        player.playSound(base, Sound.BLOCK_BEACON_ACTIVATE, 1f, 1.6f);

        Firework fw = w.spawn(base.clone().add(0, 1, 0), Firework.class, f -> {
            FireworkMeta meta = f.getFireworkMeta();
            meta.addEffect(FireworkEffect.builder()
                    .with(FireworkEffect.Type.BALL_LARGE)
                    .withColor(ICE, PALE)
                    .withFade(Color.WHITE)
                    .withTrail().withFlicker().build());
            f.setFireworkMeta(meta);
        });
        fw.detonate();
    }
}
