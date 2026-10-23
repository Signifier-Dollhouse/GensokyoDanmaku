package vibe.liteming.gensokyodanmaku.content.client.beaten;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.joml.Vector3f;
import vibe.liteming.gensokyodanmaku.content.effect.BeatenMobState;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

import java.util.ArrayList;
import java.util.List;

/** Original charge/burst/landing cadence; glow and postprocessing remain external effects. */
@EventBusSubscriber(modid = GensokyoDanmaku.MODID, value = Dist.CLIENT)
public final class BeatenVisualManager {
    private static final Vector3f PALE = new Vector3f(0.72f, 0.92f, 1);
    private static final Vector3f BLUE = new Vector3f(0.28f, 0.48f, 1);
    private static final Vector3f ROSE = new Vector3f(0.92f, 0.34f, 0.72f);
    private static final List<Burst> ACTIVE = new ArrayList<>();
    private static ClientLevel activeLevel;

    private BeatenVisualManager() {}

    public static void phaseChanged(Mob mob, int previous, int phase, long startedAt) {
        var level = Minecraft.getInstance().level;
        if (level == null || mob.level() != level) return;
        ensureLevel(level);
        if (phase == BeatenMobState.DEFEAT && level.getGameTime() - startedAt <= 11) {
            ACTIVE.removeIf(burst -> burst.entityId == mob.getId());
            ACTIVE.add(new Burst(mob.getId(), mob.position().add(0, mob.getBbHeight() * 0.54f, 0),
                    Mth.clamp(mob.getBbHeight() * 0.72f, 0.85f, 3.2f), startedAt));
            if (ACTIVE.size() > 24) ACTIVE.removeFirst();
        } else if (phase == BeatenMobState.PRONE && previous == BeatenMobState.FALLING) {
            float scale = Mth.clamp(mob.getBbWidth() * 1.15f, 0.65f, 2.4f);
            for (int i = 0; i < 12; i++) {
                double angle = i * Mth.TWO_PI / 12f;
                double speed = (0.045 + level.random.nextDouble() * 0.055) * scale;
                level.addParticle(new DustParticleOptions(PALE, 0.52f), mob.getX(), mob.getY() + 0.05, mob.getZ(),
                        Math.cos(angle) * speed, 0.025 + level.random.nextDouble() * 0.035, Math.sin(angle) * speed);
            }
        }
    }

    private static void ensureLevel(ClientLevel level) {
        if (activeLevel != level) {
            ACTIVE.clear();
            activeLevel = level;
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        ensureLevel(mc.level);
        if (mc.level == null || mc.isPaused()) return;
        for (Burst burst : ACTIVE) {
            int age = (int) (mc.level.getGameTime() - burst.startedAt);
            if (age > 0 && age <= 11) {
                for (int i = 0; i < 2; i++) {
                    float angle = mc.level.random.nextFloat() * Mth.TWO_PI;
                    double radius = burst.scale * (0.15 + mc.level.random.nextDouble() * 0.28);
                    double x = Mth.cos(angle) * radius, y = Mth.sin(angle) * radius;
                    mc.level.addParticle(new DustParticleOptions(i == 0 ? BLUE : ROSE, 0.65f),
                            burst.origin.x + x, burst.origin.y + y, burst.origin.z,
                            -y * 0.06, x * 0.06, (mc.level.random.nextDouble() - 0.5) * 0.0048);
                }
            }
            if (age >= 4 && !burst.emitted) {
                burst.emitted = true;
                int count = burst.scale > 2.2f ? 36 : 28;
                for (int i = 0; i < count; i++) {
                    double angle = mc.level.random.nextDouble() * Mth.TWO_PI;
                    Vec3 direction = new Vec3(Math.cos(angle), mc.level.random.nextDouble() * 1.3 - 0.65,
                            Math.sin(angle)).normalize().scale((0.1 + mc.level.random.nextDouble() * 0.16) * burst.scale);
                    Vector3f color = switch (i % 3) { case 0 -> PALE; case 1 -> BLUE; default -> ROSE; };
                    mc.level.addParticle(new DustParticleOptions(color, Mth.clamp(burst.scale * 0.55f, 0.55f, 1.5f)),
                            burst.origin.x, burst.origin.y, burst.origin.z, direction.x, direction.y, direction.z);
                }
                mc.level.playLocalSound(burst.origin.x, burst.origin.y, burst.origin.z,
                        SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 0.9f, 0.72f, false);
            }
        }
        ACTIVE.removeIf(burst -> mc.level.getGameTime() - burst.startedAt > 11);
    }

    private static final class Burst {
        final int entityId;
        final Vec3 origin;
        final float scale;
        final long startedAt;
        boolean emitted;

        Burst(int entityId, Vec3 origin, float scale, long startedAt) {
            this.entityId = entityId;
            this.origin = origin;
            this.scale = scale;
            this.startedAt = startedAt;
        }
    }
}
