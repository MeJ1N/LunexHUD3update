package dev.lunex.hud;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class LunexFeatures {

    private static final Random RNG = new Random();

    public static final String[] KILL_STYLES = {"Молния", "Души", "Фейерверк", "Тотем", "Огонь", "Сердца", "Пепел", "Лёд", "Чёрная дыра"};
    public static final String[] AMBIENCE_NAMES = {"Выкл", "Закат", "Ночь", "Холод", "Тепло"};
    public static final int[] AMBIENCE_COLORS = {0x00000000, 0x30FF7A1A, 0x500A1450, 0x2A3CB4FF, 0x28FFB03C};
    public static final String[] WEATHER_NAMES = {"Авто", "Ясно", "Дождь", "Гроза", "Снег"};

    // particle colours
    private static final ParticleEffect LINE = new DustParticleEffect(0xA58BFF, 0.4f);
    private static final ParticleEffect LAND = new DustParticleEffect(0xFF5555, 0.6f);
    private static final ParticleEffect CRYSTAL_A = new DustParticleEffect(0xB07CFF, 1.0f);
    private static final ParticleEffect CRYSTAL_B = new DustParticleEffect(0x6FE7FF, 1.0f);
    private static final ParticleEffect ICE_BLOCK = new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState());
    private static final ParticleEffect BOLT = new DustParticleEffect(0xD6E6FF, 1.4f);

    private static boolean addedNightVision = false;
    private static int tickCount = 0;

    // entities we hit or aimed at recently (for kill effect)
    private static final Map<Entity, Integer> tracked = new HashMap<>();

    // Target ESP
    private static Entity espTarget = null;
    private static int espTicks = 0;

    // active lightning bolts: x, y, z, ticks left
    private static final List<double[]> bolts = new ArrayList<>();
    // timed kill effects: style, x, y, z, width, height, age, total ticks
    private static final List<double[]> timedFx = new ArrayList<>();

    // floating damage numbers (drawn by the HUD)
    public static class DamageNumber {
        public final double x;
        public final double y;
        public final double z;
        public final String text;
        public final int rgb;
        public final long born;

        DamageNumber(double x, double y, double z, String text, int rgb, long born) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.text = text;
            this.rgb = rgb;
            this.born = born;
        }
    }

    public static final List<DamageNumber> DAMAGE = new ArrayList<>();
    private static final Map<Entity, Float> lastHealth = new HashMap<>();

    // target info panel
    private static Entity infoTarget = null;
    private static int infoTicks = 0;

    // smooth position of the Target ESP entity for the HUD effect
    private static final double[] tgtPrev = new double[3];
    private static final double[] tgtCur = new double[3];
    private static long tgtNanos = 0L;
    private static Entity tgtEntity = null;

    // smooth positions of friends (entity id -> prevX, prevY, prevZ, curX, curY, curZ)
    private static Map<Integer, double[]> friendPos = new HashMap<>();
    private static long friendNanos = 0L;

    // smooth camera position for the HUD waypoint lines
    private static final double[] camPrev = new double[3];
    private static final double[] camCur = new double[3];
    private static long camNanos = 0L;
    private static boolean camInit = false;

    // entities we just hit (hit particles are spawned on the next tick)
    private static final List<Entity> hitQueue = new ArrayList<>();

    // saved game options for the optimization toggles
    private static boolean prevViewCap = false;
    private static boolean prevSimCap = false;
    private static boolean prevNoShadows = false;
    private static boolean optionsInit = false;

    /** Called when the player attacks an entity. */
    public static void onAttack(Entity e) {
        espTarget = e;
        espTicks = 100; // 5 seconds
        tracked.put(e, 100);
        infoTarget = e;
        infoTicks = 100;
        hitQueue.add(e);
    }

    private static void trackTarget(Entity e) {
        if (tgtEntity != e) {
            tgtEntity = e;
            tgtCur[0] = e.getX();
            tgtCur[1] = e.getY();
            tgtCur[2] = e.getZ();
            System.arraycopy(tgtCur, 0, tgtPrev, 0, 3);
        } else {
            System.arraycopy(tgtCur, 0, tgtPrev, 0, 3);
            tgtCur[0] = e.getX();
            tgtCur[1] = e.getY();
            tgtCur[2] = e.getZ();
        }
        tgtNanos = System.nanoTime();
    }

    /** Current Target ESP entity, or null when there is none. */
    public static Entity getEspTarget() {
        if (espTarget != null && espTicks > 0 && !espTarget.isRemoved() && espTarget.isAlive()) return espTarget;
        return null;
    }

    /** Target position smoothed between two client ticks. */
    public static void getTargetPos(double[] out) {
        double t = Math.max(0.0, Math.min((System.nanoTime() - tgtNanos) / 50000000.0, 1.0));
        for (int i = 0; i < 3; i++) {
            out[i] = tgtPrev[i] + (tgtCur[i] - tgtPrev[i]) * t;
        }
    }

    private static void addDamageNumber(LivingEntity e, double dmg) {
        String txt = Math.abs(dmg - Math.rint(dmg)) < 0.05
                ? String.valueOf((long) Math.rint(dmg))
                : String.format(Locale.ROOT, "%.1f", dmg);
        int rgb = dmg >= 8.0 ? 0xFF4D3A : (dmg >= 4.0 ? 0xFFB02E : 0xFFE8C2);
        DAMAGE.add(new DamageNumber(
                e.getX() + (RNG.nextDouble() - 0.5) * 0.6,
                e.getY() + e.getHeight() + 0.2,
                e.getZ() + (RNG.nextDouble() - 0.5) * 0.6,
                "-" + txt, rgb, System.nanoTime()));
        if (DAMAGE.size() > 24) DAMAGE.remove(0);
    }

    private static void trackFriends(MinecraftClient mc, ClientPlayerEntity p) {
        Map<Integer, double[]> next = new HashMap<>();
        if (LunexSettings.friendIcons && LunexFriends.count() > 0) {
            for (var pl : mc.world.getPlayers()) {
                if (pl == p || !LunexFriends.isFriend(pl)) continue;
                double[] old = friendPos.get(pl.getId());
                double[] a = new double[6];
                a[3] = pl.getX();
                a[4] = pl.getY();
                a[5] = pl.getZ();
                if (old == null) {
                    a[0] = a[3];
                    a[1] = a[4];
                    a[2] = a[5];
                } else {
                    a[0] = old[3];
                    a[1] = old[4];
                    a[2] = old[5];
                }
                next.put(pl.getId(), a);
            }
        }
        friendPos = next;
        friendNanos = System.nanoTime();
    }

    /** Friend position smoothed between two client ticks. Returns false if the friend is not tracked. */
    public static boolean getFriendPos(int id, double[] out) {
        double[] a = friendPos.get(id);
        if (a == null) return false;
        double t = Math.max(0.0, Math.min((System.nanoTime() - friendNanos) / 50000000.0, 1.0));
        for (int i = 0; i < 3; i++) {
            out[i] = a[i] + (a[3 + i] - a[i]) * t;
        }
        return true;
    }

    private static void updateCamera(ClientPlayerEntity p) {
        if (!camInit) {
            camCur[0] = p.getX();
            camCur[1] = p.getEyeY();
            camCur[2] = p.getZ();
            System.arraycopy(camCur, 0, camPrev, 0, 3);
            camInit = true;
        } else {
            System.arraycopy(camCur, 0, camPrev, 0, 3);
            camCur[0] = p.getX();
            camCur[1] = p.getEyeY();
            camCur[2] = p.getZ();
        }
        camNanos = System.nanoTime();
    }

    /** Camera position smoothed between two client ticks (for per-frame HUD drawing). */
    public static void getCamera(double[] out) {
        double t = Math.max(0.0, Math.min((System.nanoTime() - camNanos) / 50000000.0, 1.0));
        for (int i = 0; i < 3; i++) {
            out[i] = camPrev[i] + (camCur[i] - camPrev[i]) * t;
        }
    }

    public static Entity getInfoTarget() {
        return infoTarget;
    }

    public static boolean isOurNightVision(StatusEffectInstance e) {
        return addedNightVision && e.getEffectType().equals(StatusEffects.NIGHT_VISION);
    }

    /** Clears the fire flag on the local player (used every tick and every frame). */
    public static void clearFire(MinecraftClient mc) {
        if (!LunexSettings.noFire || mc.player == null) return;
        if (mc.player.isOnFire()) {
            mc.player.setFireTicks(0);
            mc.player.setOnFire(false);
        }
    }

    /** Applies / restores the game options controlled by the optimization toggles. */
    private static void syncOptions(MinecraftClient mc) {
        if (!optionsInit) {
            // first tick after start: re-apply limits that were saved last time
            optionsInit = true;
            prevNoShadows = LunexSettings.noShadows;
            prevViewCap = LunexSettings.viewCap;
            prevSimCap = LunexSettings.simCap;
            if (LunexSettings.noShadows) {
                mc.options.getEntityShadows().setValue(false);
            }
            if (LunexSettings.viewCap) {
                mc.options.getViewDistance().setValue(Math.min(mc.options.getViewDistance().getValue(), 8));
            }
            if (LunexSettings.simCap) {
                mc.options.getSimulationDistance().setValue(Math.min(mc.options.getSimulationDistance().getValue(), 6));
            }
            return;
        }
        if (LunexSettings.noShadows != prevNoShadows) {
            if (LunexSettings.noShadows) {
                LunexSettings.savedShadows = mc.options.getEntityShadows().getValue();
                mc.options.getEntityShadows().setValue(false);
            } else {
                mc.options.getEntityShadows().setValue(LunexSettings.savedShadows);
            }
            prevNoShadows = LunexSettings.noShadows;
            LunexSettings.save();
        }
        if (LunexSettings.viewCap != prevViewCap) {
            if (LunexSettings.viewCap) {
                LunexSettings.savedView = mc.options.getViewDistance().getValue();
                mc.options.getViewDistance().setValue(Math.min(LunexSettings.savedView, 8));
            } else {
                mc.options.getViewDistance().setValue(LunexSettings.savedView);
            }
            prevViewCap = LunexSettings.viewCap;
            LunexSettings.save();
        }
        if (LunexSettings.simCap != prevSimCap) {
            if (LunexSettings.simCap) {
                LunexSettings.savedSim = mc.options.getSimulationDistance().getValue();
                mc.options.getSimulationDistance().setValue(Math.min(LunexSettings.savedSim, 6));
            } else {
                mc.options.getSimulationDistance().setValue(LunexSettings.savedSim);
            }
            prevSimCap = LunexSettings.simCap;
            LunexSettings.save();
        }
    }

    public static void tick(MinecraftClient mc) {
        syncOptions(mc);
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) {
            tracked.clear();
            friendPos.clear();
            lastHealth.clear();
            DAMAGE.clear();
            bolts.clear();
            timedFx.clear();
            hitQueue.clear();
            camInit = false;
            infoTarget = null;
            espTarget = null;
            addedNightVision = false;
            return;
        }
        tickCount++;
        updateCamera(p);
        trackFriends(mc, p);

        // ---- Fullbright (client-side night vision, no icon, no particles)
        if (LunexSettings.fullbright) {
            StatusEffectInstance cur = p.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (cur == null || (addedNightVision && cur.getDuration() < 2000)) {
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 20000, 0, false, false, false));
                addedNightVision = true;
            }
        } else if (addedNightVision) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
            addedNightVision = false;
        }

        // ---- No fire overlay
        clearFire(mc);

        // ---- remember whoever we are aiming at
        Entity aimed = mc.targetedEntity;
        if (aimed instanceof LivingEntity && aimed != p && aimed.isAlive()) {
            espTarget = aimed;
            espTicks = Math.max(espTicks, 30);
            tracked.put(aimed, 100);
            infoTarget = aimed;
            infoTicks = Math.max(infoTicks, 40);
        }
        if (infoTarget != null) {
            infoTicks--;
            if (infoTicks <= 0 || infoTarget.isRemoved()) infoTarget = null;
        }

        // ---- hit particles
        for (Entity he : hitQueue) {
            if (LunexSettings.hitParticles && he.isAlive()) spawnHit(mc, he);
        }
        hitQueue.clear();

        // ---- Target ESP: crystals orbiting the target
        if (espTarget != null) {
            if (!LunexSettings.targetEsp || espTicks <= 0 || espTarget.isRemoved() || !espTarget.isAlive()) {
                espTarget = null;
            } else {
                trackTarget(espTarget);
                espTicks--;
            }
        }

        // ---- Kill effect: lightning + victim vanishes
        Iterator<Map.Entry<Entity, Integer>> it = tracked.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Entity, Integer> en = it.next();
            Entity e = en.getKey();
            int left = en.getValue() - 1;
            if (left <= 0 || e.isRemoved()) {
                lastHealth.remove(e);
                it.remove();
                continue;
            }
            en.setValue(left);
            if (e instanceof LivingEntity lv) {
                float hp = lv.getHealth() + lv.getAbsorptionAmount();
                Float prev = lastHealth.put(e, hp);
                if (LunexSettings.damageNumbers && prev != null && hp < prev - 0.05f) {
                    addDamageNumber(lv, prev - hp);
                }
            }
            if (LunexSettings.killEffect && e instanceof LivingEntity le && le.getHealth() <= 0.0f) {
                lastHealth.remove(e);
                it.remove();
                killEffect(mc, le);
            }
        }
        final long nowNs = System.nanoTime();
        DAMAGE.removeIf(d -> nowNs - d.born > 1400000000L);

        Iterator<double[]> fit = timedFx.iterator();
        while (fit.hasNext()) {
            double[] fx = fit.next();
            runTimedEffect(mc, fx);
            fx[6] += 1;
            if (fx[6] >= fx[7]) fit.remove();
        }

        Iterator<double[]> bit = bolts.iterator();
        while (bit.hasNext()) {
            double[] b = bit.next();
            spawnBolt(mc, b[0], b[1], b[2]);
            b[3] -= 1;
            if (b[3] <= 0) bit.remove();
        }

        // ---- Weather (client side only)
        if (LunexSettings.weatherMode != 0) {
            int wm = LunexSettings.weatherMode;
            float rain = (wm == 2 || wm == 3) ? 1.0f : 0.0f;
            float thunder = wm == 3 ? 1.0f : 0.0f;
            mc.world.setRainGradient(rain);
            mc.world.setThunderGradient(thunder);
            if (wm == 4) {
                spawnSnow(mc, p);
            }
        }

        // ---- "Leek": wet ground
        if (LunexSettings.leek) {
            spawnWetGround(mc, p);
        }

        // ---- Projectile trajectory
        if (LunexSettings.trajectory && (!LunexSettings.ecoParticles || tickCount % 2 == 0)) {
            spawnTrajectory(mc, p);
        }
    }

    // ------------------------------------------------------------------ Target ESP

    // ------------------------------------------------------------------ Kill effect

    private static void killEffect(MinecraftClient mc, LivingEntity e) {
        double x = e.getX();
        double y = e.getY();
        double z = e.getZ();
        double h = e.getHeight();
        double w = e.getWidth();

        // victim vanishes (client side only)
        mc.world.removeEntity(e.getId(), Entity.RemovalReason.DISCARDED);

        int style = LunexSettings.killStyle;
        int n = LunexSettings.ecoParticles ? 1 : 2;
        switch (style) {
            case 1 -> burst(mc, x, y, z, w, h, ParticleTypes.SOUL, ParticleTypes.SOUL_FIRE_FLAME, 14 * n, 0.12);
            case 2 -> burst(mc, x, y, z, w, h, ParticleTypes.FIREWORK, ParticleTypes.END_ROD, 20 * n, 0.25);
            case 3 -> burst(mc, x, y, z, w, h, ParticleTypes.TOTEM_OF_UNDYING, ParticleTypes.END_ROD, 20 * n, 0.3);
            case 4 -> burst(mc, x, y, z, w, h, ParticleTypes.FLAME, ParticleTypes.LARGE_SMOKE, 18 * n, 0.08);
            case 5 -> burst(mc, x, y, z, w, h, ParticleTypes.HEART, ParticleTypes.HAPPY_VILLAGER, 10 * n, 0.1);
            case 6, 7, 8 -> timedFx.add(new double[]{style, x, y, z, w, h, 0, 44});
            default -> {
                bolts.add(new double[]{x, y, z, 8});
                mc.getSoundManager().play(PositionedSoundInstance.master(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.8f));
            }
        }

        int poofs = LunexSettings.ecoParticles ? 10 : 24;
        for (int i = 0; i < poofs; i++) {
            mc.particleManager.addParticle(ParticleTypes.POOF,
                    x + (RNG.nextDouble() - 0.5) * w * 1.5,
                    y + RNG.nextDouble() * h,
                    z + (RNG.nextDouble() - 0.5) * w * 1.5,
                    (RNG.nextDouble() - 0.5) * 0.1, 0.05, (RNG.nextDouble() - 0.5) * 0.1);
        }
    }

    private static void burst(MinecraftClient mc, double x, double y, double z, double w, double h,
                              ParticleEffect a, ParticleEffect b, int count, double up) {
        for (int i = 0; i < count; i++) {
            ParticleEffect fx = (i % 2 == 0) ? a : b;
            mc.particleManager.addParticle(fx,
                    x + (RNG.nextDouble() - 0.5) * w * 1.5,
                    y + RNG.nextDouble() * h,
                    z + (RNG.nextDouble() - 0.5) * w * 1.5,
                    (RNG.nextDouble() - 0.5) * 0.25, up * (0.5 + RNG.nextDouble()), (RNG.nextDouble() - 0.5) * 0.25);
        }
    }

    /** Multi-phase kill effects: 6 burns and crumbles to ash, 7 freezes and shatters, 8 is pulled into a black hole. */
    private static void runTimedEffect(MinecraftClient mc, double[] f) {
        int style = (int) f[0];
        double x = f[1];
        double y = f[2];
        double z = f[3];
        double w = f[4];
        double h = f[5];
        int age = (int) f[6];
        int n = LunexSettings.ecoParticles ? 1 : 2;

        if (style == 6) {
            if (age < 16) {
                burst(mc, x, y, z, w, h, ParticleTypes.FLAME, ParticleTypes.FLAME, 7 * n, 0.03);
                if (age % 3 == 0) {
                    burst(mc, x, y + h * 0.6, z, w, h * 0.5, ParticleTypes.LARGE_SMOKE, ParticleTypes.LARGE_SMOKE, 2 * n, 0.05);
                }
            } else if (age < 34) {
                if (age == 16) {
                    burst(mc, x, y, z, w, h, ParticleTypes.POOF, ParticleTypes.ASH, 24 * n, 0.05);
                }
                burst(mc, x, y, z, w, h, ParticleTypes.ASH, ParticleTypes.WHITE_ASH, 8 * n, -0.02);
            }
        } else if (style == 7) {
            if (age < 14) {
                burst(mc, x, y, z, w, h, ParticleTypes.SNOWFLAKE, ParticleTypes.END_ROD, 6 * n, 0.01);
                burst(mc, x, y, z, w, h, ICE_BLOCK, ICE_BLOCK, 2 * n, 0.0);
            } else if (age == 14) {
                burst(mc, x, y, z, w, h, ICE_BLOCK, ParticleTypes.SNOWFLAKE, 40 * n, 0.2);
            } else if (age < 30) {
                burst(mc, x, y, z, w, h, ParticleTypes.SNOWFLAKE, ParticleTypes.SNOWFLAKE, 4 * n, -0.02);
            }
        } else if (style == 8) {
            double cx = x;
            double cy = y + h + 1.2;
            double cz = z;
            if (age < 40) {
                double r = 0.9 * (1.0 - age / 60.0);
                int ring = LunexSettings.ecoParticles ? 4 : 8;
                for (int k = 0; k < ring; k++) {
                    double a = age * 0.6 + k * (Math.PI * 2.0 / ring);
                    mc.particleManager.addParticle(ParticleTypes.SMOKE,
                            cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r, 0.0, 0.0, 0.0);
                    if (k % 2 == 0) {
                        mc.particleManager.addParticle(ParticleTypes.WITCH,
                                cx + Math.cos(a) * r * 0.8, cy + 0.05, cz + Math.sin(a) * r * 0.8, 0.0, 0.0, 0.0);
                    }
                }
                int pull = LunexSettings.ecoParticles ? 5 : 10;
                for (int k = 0; k < pull; k++) {
                    double bx = x + (RNG.nextDouble() - 0.5) * w * 1.5;
                    double by = y + RNG.nextDouble() * h;
                    double bz = z + (RNG.nextDouble() - 0.5) * w * 1.5;
                    // portal particles fly from (position + velocity) to position: from the body into the hole
                    mc.particleManager.addParticle(ParticleTypes.PORTAL, cx, cy, cz, bx - cx, by - cy, bz - cz);
                }
            } else if (age == 40) {
                burst(mc, cx, cy - 0.4, cz, 1.0, 1.0, ParticleTypes.SMOKE, ParticleTypes.WITCH, 24 * n, 0.05);
            }
        }
    }

    private static void spawnBolt(MinecraftClient mc, double bx, double by, double bz) {
        double top = 24.0;
        double sx = 0.0;
        double sz = 0.0;
        double step = LunexSettings.ecoParticles ? 0.9 : 0.6;
        for (double yy = by + top; yy > by; yy -= step) {
            sx = (sx + (RNG.nextDouble() - 0.5) * 0.7) * 0.9;
            sz = (sz + (RNG.nextDouble() - 0.5) * 0.7) * 0.9;
            double frac = (yy - by) / top;
            double x = bx + sx * (0.2 + frac);
            double z = bz + sz * (0.2 + frac);
            mc.particleManager.addParticle(BOLT, x, yy, z, 0.0, 0.0, 0.0);
            if (RNG.nextInt(3) == 0) {
                mc.particleManager.addParticle(ParticleTypes.ELECTRIC_SPARK, x, yy, z, 0.0, 0.0, 0.0);
            }
        }
        // flash at the ground
        for (int i = 0; i < 6; i++) {
            mc.particleManager.addParticle(ParticleTypes.ELECTRIC_SPARK,
                    bx + (RNG.nextDouble() - 0.5), by + RNG.nextDouble() * 1.5, bz + (RNG.nextDouble() - 0.5),
                    (RNG.nextDouble() - 0.5) * 0.3, 0.1, (RNG.nextDouble() - 0.5) * 0.3);
        }
    }

    // ------------------------------------------------------------------ Waypoints

    // ------------------------------------------------------------------ Weather extras

    private static void spawnSnow(MinecraftClient mc, ClientPlayerEntity p) {
        int n = LunexSettings.ecoParticles ? 6 : 14;
        for (int i = 0; i < n; i++) {
            double x = p.getX() + (RNG.nextDouble() - 0.5) * 24.0;
            double z = p.getZ() + (RNG.nextDouble() - 0.5) * 24.0;
            double y = p.getY() + 4.0 + RNG.nextDouble() * 6.0;
            mc.particleManager.addParticle(ParticleTypes.SNOWFLAKE, x, y, z,
                    (RNG.nextDouble() - 0.5) * 0.02, -0.12, (RNG.nextDouble() - 0.5) * 0.02);
        }
    }

    /** Small water ripples on the ground around the player: the ground looks wet. */
    private static void spawnWetGround(MinecraftClient mc, ClientPlayerEntity p) {
        if (tickCount % 2 != 0) return;
        int n = LunexSettings.ecoParticles ? 3 : 7;
        for (int i = 0; i < n; i++) {
            double x = p.getX() + (RNG.nextDouble() - 0.5) * 16.0;
            double z = p.getZ() + (RNG.nextDouble() - 0.5) * 16.0;
            Vec3d from = new Vec3d(x, p.getY() + 1.0, z);
            Vec3d to = new Vec3d(x, p.getY() - 5.0, z);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(from, to,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
            if (hit.getType() == HitResult.Type.MISS) continue;
            Vec3d pos = hit.getPos();
            mc.particleManager.addParticle(ParticleTypes.RAIN, pos.x, pos.y + 0.02, pos.z, 0.0, 0.0, 0.0);
        }
    }

    // ------------------------------------------------------------------ Hit particles

    private static void spawnHit(MinecraftClient mc, Entity e) {
        int n = LunexSettings.ecoParticles ? 6 : 14;
        double cy = e.getY() + e.getHeight() * 0.6;
        for (int i = 0; i < n; i++) {
            ParticleEffect fx = (i % 2 == 0) ? ParticleTypes.CRIT : CRYSTAL_A;
            mc.particleManager.addParticle(fx, e.getX(), cy, e.getZ(),
                    (RNG.nextDouble() - 0.5) * 0.6, RNG.nextDouble() * 0.35, (RNG.nextDouble() - 0.5) * 0.6);
        }
    }

    // ------------------------------------------------------------------ Trajectory

    private static boolean isThrowable(ItemStack s) {
        return s.isOf(Items.ENDER_PEARL) || s.isOf(Items.SNOWBALL) || s.isOf(Items.EGG);
    }

    private static void spawnTrajectory(MinecraftClient mc, ClientPlayerEntity p) {
        double speed;
        double gravity;
        ItemStack active = p.isUsingItem() ? p.getActiveItem() : ItemStack.EMPTY;
        if (active.isOf(Items.BOW)) {
            float charge = Math.min(p.getItemUseTime() / 20.0f, 1.0f);
            float f = (charge * charge + charge * 2.0f) / 3.0f;
            if (f < 0.1f) return;
            speed = f * 3.0;
            gravity = 0.05;
        } else if (active.isOf(Items.TRIDENT)) {
            speed = 2.5;
            gravity = 0.05;
        } else if (isThrowable(p.getMainHandStack()) || isThrowable(p.getOffHandStack())) {
            speed = 1.5;
            gravity = 0.03;
        } else {
            return;
        }

        double yr = Math.toRadians(p.getYaw());
        double pr = Math.toRadians(p.getPitch());
        Vec3d vel = new Vec3d(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr)).multiply(speed);
        Vec3d pos = new Vec3d(p.getX(), p.getEyeY() - 0.1, p.getZ());
        Vec3d eye = new Vec3d(p.getX(), p.getEyeY(), p.getZ());

        double spacing = (LunexSettings.ecoParticles || LunexSettings.lightTrajectory) ? 1.0 : 0.6;
        int maxPoints = LunexSettings.lightTrajectory ? 20 : 40;
        int points = 0;
        double acc = 0.0;

        for (int i = 0; i < 60; i++) {
            Vec3d next = pos.add(vel);
            BlockHitResult hit = mc.world.raycast(new RaycastContext(pos, next,
                    RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, p));
            boolean hitBlock = hit.getType() != HitResult.Type.MISS;
            Vec3d end = hitBlock ? hit.getPos() : next;

            Vec3d seg = end.subtract(pos);
            double len = seg.length();
            if (len > 1.0E-4) {
                Vec3d dir = seg.multiply(1.0 / len);
                while (acc <= len && points < maxPoints) {
                    Vec3d q = pos.add(dir.multiply(acc));
                    // skip dots right in front of the camera so the line never covers the view
                    if (q.distanceTo(eye) > 2.0) {
                        mc.particleManager.addParticle(LINE, q.x, q.y, q.z, 0.0, 0.0, 0.0);
                        points++;
                    }
                    acc += spacing;
                }
                acc -= len;
            }
            if (hitBlock) {
                for (int k = 0; k < 8; k++) {
                    double a = k * (Math.PI * 2.0 / 8.0);
                    mc.particleManager.addParticle(LAND,
                            end.x + Math.cos(a) * 0.3, end.y + 0.05, end.z + Math.sin(a) * 0.3, 0.0, 0.0, 0.0);
                }
                break;
            }
            if (next.y < -70.0) break;
            pos = next;
            vel = vel.multiply(0.99).add(0.0, -gravity, 0.0);
        }
    }
}
