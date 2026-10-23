package vibe.liteming.gensokyodanmaku.content.effect;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

/** Server-owned counterpart of YH's three-phase Youkai defeat, available to any mob. */
public final class BeatenMobState {
    public static final int NONE = 0, DEFEAT = 1, FALLING = 2, PRONE = 3;
    public static final int DEFEAT_ANIMATION_TICKS = 20;
    public static final int FALL_ANIMATION_MIN_TICKS = 6;
    public static final int FALL_SPIN_TICKS = 12;
    private static final double FALL_STEP = 0.2D;
    private static final String PHASE = "gensokyo_danmaku:beaten_phase";
    private static final String START = "gensokyo_danmaku:beaten_phase_start";

    private BeatenMobState() {}

    public static int phase(LivingEntity entity) {
        return entity.getPersistentData().getInt(PHASE);
    }

    public static int phaseTicks(LivingEntity entity) {
        return (int) Math.max(0, entity.level().getGameTime() - entity.getPersistentData().getLong(START));
    }

    @SuppressWarnings("unchecked")
    public static void begin(Mob mob) {
        if (phase(mob) == NONE) {
            ((Brain<Mob>) mob.getBrain()).stopAll((ServerLevel) mob.level(), mob);
            change(mob, DEFEAT);
        }
    }

    public static void tick(Mob mob) {
        begin(mob);
        mob.setNoGravity(false);
        mob.setDeltaMovement(Vec3.ZERO);
        if (phase(mob) == DEFEAT) {
            if (phaseTicks(mob) >= DEFEAT_ANIMATION_TICKS) change(mob, FALLING);
        } else if (phase(mob) == FALLING) {
            if (phaseTicks(mob) >= FALL_ANIMATION_MIN_TICKS && mob.onGround()) change(mob, PRONE);
            else mob.move(MoverType.SELF, new Vec3(0, -FALL_STEP, 0));
        } else if (phase(mob) == PRONE && !mob.onGround()) {
            change(mob, FALLING);
        }
    }

    public static void clear(Mob mob) {
        if (phase(mob) != NONE) change(mob, NONE);
    }

    private static void change(Mob mob, int phase) {
        long now = mob.level().getGameTime();
        receive(mob, phase, now);
        GensokyoDanmaku.HANDLER.toTrackingPlayers(new BeatenStateToClient(mob, phase, now), mob);
    }

    public static void receive(Mob mob, int phase, long startedAt) {
        mob.getPersistentData().putInt(PHASE, phase);
        mob.getPersistentData().putLong(START, startedAt);
    }

    public static void syncToPlayer(LivingEntity entity, ServerPlayer player) {
        if (entity instanceof Mob mob && phase(mob) != NONE) {
            GensokyoDanmaku.HANDLER.toClientPlayer(new BeatenStateToClient(mob, phase(mob),
                    mob.getPersistentData().getLong(START)), player);
        }
    }
}
