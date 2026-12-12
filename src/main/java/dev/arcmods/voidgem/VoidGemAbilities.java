package dev.arcmods.voidgem;

import dev.xoperr.blissgems.api.BlissGemsAPI;
import dev.xoperr.blissgems.api.GemAbilityHandler;
import dev.xoperr.blissgems.api.GemPassiveHandler;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Snowball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Ability logic for the Void Gem. All damage values are Bukkit health points (2 HP = 1 heart). */
public final class VoidGemAbilities implements GemAbilityHandler, GemPassiveHandler, Listener {
    private static final String CHARGE_KEY = "void-abyssal-charge";
    private static final String RIFT_KEY = "void-gravitational-rift";
    private static final String HORIZON_KEY = "void-event-horizon";

    private static final TextColor BAR_LABEL = TextColor.color(72, 72, 78);
    private static final TextColor BAR_FILLED = TextColor.color(120, 120, 128);
    private static final TextColor BAR_EMPTY = TextColor.color(30, 30, 34);
    private static final TextColor BAR_PERCENT = TextColor.color(170, 170, 178);
    private static final Particle.DustOptions VOID_DUST =
            new Particle.DustOptions(Color.fromRGB(24, 24, 30), 1.25f);
    private static final Particle.DustOptions SILVER_DUST =
            new Particle.DustOptions(Color.fromRGB(128, 128, 138), 1.05f);

    private final VoidGemPlugin plugin;
    private final BlissGemsAPI bliss;

    private final Map<UUID, Integer> chargePercent = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> chargeTasks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> riftTasks = new ConcurrentHashMap<>();
    private final Map<UUID, BukkitTask> horizonTasks = new ConcurrentHashMap<>();
    private final Map<UUID, Long> activeRifts = new ConcurrentHashMap<>();
    private final Map<UUID, Double> projectileDamage = new ConcurrentHashMap<>();
    private final Map<UUID, UUID> projectileOwners = new ConcurrentHashMap<>();
    private final Map<UUID, Map<UUID, Long>> markedTargets = new ConcurrentHashMap<>();
    private final Set<UUID> applyingAbilityDamage = ConcurrentHashMap.newKeySet();

    public VoidGemAbilities(VoidGemPlugin plugin, BlissGemsAPI bliss) {
        this.plugin = plugin;
        this.bliss = bliss;
    }

    // Mythic primary: first click starts charging; the next click launches the shot.
    @Override
    public void onPrimary(Player player, int tier) {
        if (tier < 2) return;
        UUID id = player.getUniqueId();
        if (chargeTasks.containsKey(id)) {
            fireChargedShot(player);
        } else {
            beginCharging(player);
        }
    }

    // Mythic secondary: a temporary defensive barrier.
    @Override
    public void onSecondary(Player player, int tier) {
        if (tier >= 2) activateGravitationalRift(player);
    }

    // Third ability (available through the server's third-ability binding): the ultimate.
    @Override
    public void onTertiary(Player player, int tier) {
        if (tier >= 2) activateEventHorizon(player);
    }

    @Override
    public void applyPassives(Player player, int tier) {
        if (tier < 2 || !plugin.getConfig().getBoolean("passives.enabled", true)) return;
        if (plugin.getConfig().getBoolean("passives.void-resistance", true)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 40, 0, true, false, true));
        }
        if (plugin.getConfig().getBoolean("passives.abyssal-power", true)) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 40, 0, true, false, true));
        }
    }

    private void beginCharging(Player player) {
        if (!bliss.getAbilityManager().canUseAbility(player, CHARGE_KEY)) return;
        UUID id = player.getUniqueId();
        chargePercent.put(id, 0);
        player.playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.8f, 0.65f);
        player.sendMessage("§8Charging §7Abyssal Charge§8... click again to fire.");
        spawnVoidBurst(player.getLocation(), 18);

        int duration = Math.max(20, plugin.getConfig().getInt("abilities.charge-duration-ticks", 300));
        BukkitTask task = new BukkitRunnable() {
            private int ticks;
            private boolean maxSoundPlayed;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    cancelCharging(player);
                    cancel();
                    return;
                }
                ticks++;
                int charge = Math.min(100, (ticks * 100) / duration);
                chargePercent.put(id, charge);
                showChargeBar(player, charge);
                if (charge >= 100 && !maxSoundPlayed) {
                    maxSoundPlayed = true;
                    player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.7f, 0.55f);
                    player.sendMessage("§8§lFully charged! §7Click again to fire.");
                }
                if (ticks % 5 == 0) {
                    Location eye = player.getEyeLocation();
                    player.getWorld().spawnParticle(Particle.DUST, eye, 3, 0.18, 0.18, 0.18, 0, SILVER_DUST);
                    player.getWorld().spawnParticle(Particle.SMOKE, eye, 2, 0.12, 0.12, 0.12, 0.01);
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        chargeTasks.put(id, task);
    }

    private void showChargeBar(Player player, int charge) {
        int filled = Math.max(0, Math.min(20, charge / 5));
        Component bar = Component.text("Abyssal Charge: ", BAR_LABEL);
        for (int i = 0; i < 20; i++) {
            bar = bar.append(Component.text("█", i < filled ? BAR_FILLED : BAR_EMPTY));
        }
        bar = bar.append(Component.text("  " + charge + "%", BAR_PERCENT));
        player.sendActionBar(bar);
    }

    private void fireChargedShot(Player player) {
        UUID id = player.getUniqueId();
        int charge = chargePercent.getOrDefault(id, 0);
        cancelCharging(player);
        if (charge < plugin.getConfig().getInt("abilities.minimum-charge-percent", 10)) {
            player.sendMessage("§8Not enough charge.");
            player.playSound(player.getLocation(), Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.6f, 0.8f);
            return;
        }

        Snowball orb = player.launchProjectile(Snowball.class);
        orb.setItem(createOrbItem());
        orb.setGravity(false);
        orb.setVelocity(player.getEyeLocation().getDirection().normalize().multiply(1.65 + (charge / 100.0) * 0.45));
        double maxDamage = plugin.getConfig().getDouble("abilities.full-charge-damage-hp", 16.8);
        projectileDamage.put(orb.getUniqueId(), maxDamage * (charge / 100.0));
        projectileOwners.put(orb.getUniqueId(), id);

        Location eye = player.getEyeLocation();
        spawnVoidBurst(eye, 20 + charge / 3);
        player.playSound(player.getLocation(), Sound.ENTITY_WITHER_SHOOT, 0.8f, 0.75f + (charge / 200.0f));
        player.sendMessage("§8Abyssal Charge fired at §7" + charge + "%§8 power.");
        setCooldown(player, CHARGE_KEY, "cooldowns.abyssal-charge", 35);
    }

    private ItemStack createOrbItem() {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setCustomModelData(9902);
            item.setItemMeta(meta);
        }
        return item;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onVoidProjectileHit(ProjectileHitEvent event) {
        Projectile projectile = event.getEntity();
        Double damage = projectileDamage.remove(projectile.getUniqueId());
        UUID ownerId = projectileOwners.remove(projectile.getUniqueId());
        if (damage == null || ownerId == null) return;

        Player owner = Bukkit.getPlayer(ownerId);
        Entity hit = event.getHitEntity();
        Location impact = projectile.getLocation();
        impact.getWorld().spawnParticle(Particle.PORTAL, impact, 24, 0.35, 0.35, 0.35, 0.1);
        impact.getWorld().spawnParticle(Particle.DUST, impact, 18, 0.28, 0.28, 0.28, 0, SILVER_DUST);
        impact.getWorld().playSound(impact, Sound.BLOCK_RESPAWN_ANCHOR_DEPLETE, 0.8f, 1.25f);

        if (owner == null || !(hit instanceof LivingEntity target) || target.equals(owner)) return;
        if (isTrusted(owner, target)) return;
        damageWithVoid(owner, target, damage);
        markTarget(owner, target);
    }

    private void activateGravitationalRift(Player player) {
        if (!bliss.getAbilityManager().canUseAbility(player, RIFT_KEY)) return;
        UUID id = player.getUniqueId();
        BukkitTask old = riftTasks.remove(id);
        if (old != null) old.cancel();

        int durationTicks = Math.max(20, plugin.getConfig().getInt("abilities.rift-duration-ticks", 120));
        double radius = plugin.getConfig().getDouble("abilities.rift-radius", 5.0);
        activeRifts.put(id, System.currentTimeMillis() + durationTicks * 50L);
        player.playSound(player.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.9f, 0.45f);
        player.sendMessage("§8Gravitational Rift activated. §7Incoming damage reduced by 50%.");
        setCooldown(player, RIFT_KEY, "cooldowns.gravitational-rift", 30);

        BukkitTask task = new BukkitRunnable() {
            private int ticks;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead() || ticks++ >= durationTicks) {
                    activeRifts.remove(id);
                    riftTasks.remove(id);
                    cancel();
                    if (player.isOnline()) player.playSound(player.getLocation(), Sound.BLOCK_BEACON_DEACTIVATE, 0.6f, 0.7f);
                    return;
                }
                Location center = player.getLocation();
                drawShieldRing(center, ticks);
                for (Entity entity : player.getWorld().getNearbyEntities(center, radius, radius, radius)) {
                    if (entity.equals(player)) continue;
                    if (entity instanceof Projectile projectile) {
                        deflectProjectile(player, projectile);
                    } else if (entity instanceof LivingEntity target && !isTrusted(player, target)) {
                        Vector away = target.getLocation().toVector().subtract(center.toVector());
                        if (away.lengthSquared() > 0.01) {
                            away.normalize().multiply(0.72).setY(0.28);
                            target.setVelocity(away);
                            markTarget(player, target);
                        }
                    }
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
        riftTasks.put(id, task);
    }

    private void deflectProjectile(Player owner, Projectile projectile) {
        if (projectile.getShooter() instanceof Player shooter &&
                (shooter.equals(owner) || bliss.getTrustedPlayersManager().isTrusted(owner, shooter))) {
            return;
        }
        Vector away = projectile.getLocation().toVector().subtract(owner.getLocation().toVector());
        if (away.lengthSquared() < 0.01) return;
        away.normalize();
        Vector current = projectile.getVelocity();
        if (current.dot(away) < 0) {
            double speed = Math.max(1.2, current.length());
            projectile.setVelocity(away.multiply(speed));
            projectile.getWorld().spawnParticle(Particle.DUST, projectile.getLocation(), 4, 0.12, 0.12, 0.12, 0, SILVER_DUST);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void reduceDamageInsideRift(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        Long until = activeRifts.get(player.getUniqueId());
        if (until != null && until > System.currentTimeMillis()) {
            double reduction = plugin.getConfig().getDouble("abilities.rift-damage-reduction", 0.50);
            event.setDamage(event.getDamage() * (1.0 - Math.max(0.0, Math.min(0.9, reduction))));
        }
    }

    private void activateEventHorizon(Player player) {
        if (!bliss.getAbilityManager().canUseAbility(player, HORIZON_KEY)) return;
        UUID id = player.getUniqueId();
        BukkitTask old = horizonTasks.remove(id);
        if (old != null) old.cancel();

        int durationTicks = Math.max(10, plugin.getConfig().getInt("abilities.horizon-channel-ticks", 40));
        double radius = plugin.getConfig().getDouble("abilities.horizon-radius", 7.0);
        double pullForce = plugin.getConfig().getDouble("abilities.horizon-pull-force", 0.34);
        Location center = player.getEyeLocation().add(player.getEyeLocation().getDirection().normalize().multiply(5.0));
        player.playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.9f, 0.55f);
        player.sendMessage("§8Event Horizon opened.");
        setCooldown(player, HORIZON_KEY, "cooldowns.event-horizon", 60);

        BukkitTask task = new BukkitRunnable() {
            private int ticks;

            @Override
            public void run() {
                if (!player.isOnline() || player.isDead()) {
                    horizonTasks.remove(id);
                    cancel();
                    return;
                }
                if (ticks++ < durationTicks) {
                    drawHorizon(center, ticks);
                    for (Entity entity : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
                        if (!(entity instanceof LivingEntity target) || target.equals(player) || isTrusted(player, target)) continue;
                        Vector toward = center.toVector().subtract(target.getLocation().toVector());
                        if (toward.lengthSquared() > 0.01) {
                            target.setVelocity(toward.normalize().multiply(pullForce).setY(0.10));
                        }
                    }
                    return;
                }

                double burstDamage = plugin.getConfig().getDouble("abilities.horizon-damage-hp", 12.0);
                for (Entity entity : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
                    if (!(entity instanceof LivingEntity target) || target.equals(player) || isTrusted(player, target)) continue;
                    damageWithVoid(player, target, burstDamage);
                    markTarget(player, target);
                    Vector outward = target.getLocation().toVector().subtract(center.toVector());
                    if (outward.lengthSquared() < 0.01) outward = new Vector(0, 0.1, 0);
                    target.setVelocity(outward.normalize().multiply(1.15).setY(0.55));
                }
                center.getWorld().spawnParticle(Particle.EXPLOSION, center, 1, 0, 0, 0, 0);
                center.getWorld().spawnParticle(Particle.PORTAL, center, 90, 1.5, 1.1, 1.5, 0.25);
                center.getWorld().spawnParticle(Particle.DUST, center, 60, 1.2, 0.8, 1.2, 0, SILVER_DUST);
                center.getWorld().playSound(center, Sound.ENTITY_GENERIC_EXPLODE, 1.0f, 0.55f);
                horizonTasks.remove(id);
                cancel();
            }
        }.runTaskTimer(plugin, 1L, 1L);
        horizonTasks.put(id, task);
    }

    private void damageWithVoid(Player owner, LivingEntity target, double damage) {
        UUID ownerId = owner.getUniqueId();
        applyingAbilityDamage.add(ownerId);
        try {
            target.damage(damage, owner);
        } finally {
            applyingAbilityDamage.remove(ownerId);
        }
    }

    private void markTarget(Player owner, LivingEntity target) {
        long expires = System.currentTimeMillis() + plugin.getConfig().getLong("passives.dark-hunger-mark-ms", 5000L);
        markedTargets.computeIfAbsent(owner.getUniqueId(), ignored -> new ConcurrentHashMap<>())
                .put(target.getUniqueId(), expires);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void applyDarkHunger(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof LivingEntity target)) return;
        UUID attackerId = attacker.getUniqueId();
        if (applyingAbilityDamage.contains(attackerId)) return;
        Map<UUID, Long> targets = markedTargets.get(attackerId);
        if (targets == null) return;
        Long expires = targets.remove(target.getUniqueId());
        if (expires == null) return;
        if (expires < System.currentTimeMillis()) return;
        double bonus = plugin.getConfig().getDouble("passives.dark-hunger-bonus", 0.20);
        event.setDamage(event.getDamage() * (1.0 + Math.max(0.0, bonus)));
        attacker.getWorld().spawnParticle(Particle.DUST, target.getLocation().add(0, 1, 0), 8, 0.25, 0.35, 0.25, 0, SILVER_DUST);
    }

    private boolean isTrusted(Player owner, LivingEntity target) {
        return target instanceof Player targetPlayer &&
                (targetPlayer.equals(owner) || bliss.getTrustedPlayersManager().isTrusted(owner, targetPlayer));
    }

    private void setCooldown(Player player, String key, String configPath, int fallback) {
        int seconds = Math.max(1, plugin.getConfig().getInt(configPath, fallback));
        bliss.getAbilityManager().setCooldown(player, key, seconds);
    }

    private void cancelCharging(Player player) {
        UUID id = player.getUniqueId();
        BukkitTask task = chargeTasks.remove(id);
        if (task != null) task.cancel();
        chargePercent.remove(id);
        if (player.isOnline()) player.sendActionBar(Component.empty());
    }

    private void drawShieldRing(Location center, int ticks) {
        double radius = 2.0;
        for (int i = 0; i < 18; i++) {
            double angle = (i / 18.0) * Math.PI * 2.0 + ticks * 0.08;
            Location point = center.clone().add(Math.cos(angle) * radius, 0.8 + Math.sin(angle * 2) * 0.18, Math.sin(angle) * radius);
            center.getWorld().spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, (i % 3 == 0) ? SILVER_DUST : VOID_DUST);
        }
        center.getWorld().spawnParticle(Particle.SQUID_INK, center.clone().add(0, 1, 0), 2, 0.5, 0.5, 0.5, 0.01);
    }

    private void drawHorizon(Location center, int ticks) {
        double radius = 1.0 + (ticks / 40.0) * 1.2;
        for (int i = 0; i < 14; i++) {
            double angle = (i / 14.0) * Math.PI * 2.0 + ticks * 0.16;
            Location point = center.clone().add(Math.cos(angle) * radius, Math.sin(angle * 2.0) * 0.35, Math.sin(angle) * radius);
            center.getWorld().spawnParticle(Particle.DUST, point, 1, 0, 0, 0, 0, (i % 4 == 0) ? SILVER_DUST : VOID_DUST);
        }
        center.getWorld().spawnParticle(Particle.PORTAL, center, 5, 0.35, 0.35, 0.35, 0.03);
        if (ticks % 6 == 0) center.getWorld().playSound(center, Sound.BLOCK_RESPAWN_ANCHOR_CHARGE, 0.25f, 0.5f + (ticks / 100.0f));
    }

    private void spawnVoidBurst(Location center, int count) {
        center.getWorld().spawnParticle(Particle.DUST, center, count, 0.35, 0.35, 0.35, 0, SILVER_DUST);
        center.getWorld().spawnParticle(Particle.SQUID_INK, center, Math.max(4, count / 3), 0.25, 0.25, 0.25, 0.01);
        center.getWorld().spawnParticle(Particle.PORTAL, center, Math.max(4, count / 2), 0.3, 0.3, 0.3, 0.05);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cleanup(event.getPlayer());
    }

    @Override
    public void cleanup(Player player) {
        cleanup(player.getUniqueId());
    }

    private void cleanup(UUID id) {
        BukkitTask charge = chargeTasks.remove(id);
        if (charge != null) charge.cancel();
        BukkitTask rift = riftTasks.remove(id);
        if (rift != null) rift.cancel();
        BukkitTask horizon = horizonTasks.remove(id);
        if (horizon != null) horizon.cancel();
        chargePercent.remove(id);
        activeRifts.remove(id);
        markedTargets.remove(id);
    }

    public void shutdown() {
        chargeTasks.values().forEach(BukkitTask::cancel);
        riftTasks.values().forEach(BukkitTask::cancel);
        horizonTasks.values().forEach(BukkitTask::cancel);
        chargeTasks.clear();
        riftTasks.clear();
        horizonTasks.clear();
        chargePercent.clear();
        activeRifts.clear();
        projectileDamage.clear();
        projectileOwners.clear();
        markedTargets.clear();
        applyingAbilityDamage.clear();
    }
}
