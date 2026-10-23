package vibe.liteming.gensokyodanmaku.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import vibe.liteming.gensokyodanmaku.compat.ysm.YSMClientCompat;
import vibe.liteming.gensokyodanmaku.content.effect.BeatenMobState;

/** YH's model-only fallback, shared by vanilla and optional Gecko renderers. */
public final class BeatenLivingPose {
    private BeatenLivingPose() {}

    public static void apply(LivingEntity entity, PoseStack pose, float partialTick) {
        if (!(entity instanceof Mob) || entity.deathTime != 0 || YSMClientCompat.isDelegatingRender()) return;
        float age = BeatenMobState.phaseTicks(entity) + partialTick;
        switch (BeatenMobState.phase(entity)) {
            case BeatenMobState.DEFEAT -> {
                float progress = Mth.clamp(age / BeatenMobState.DEFEAT_ANIMATION_TICKS, 0, 1);
                float recoil = Mth.sin(Mth.PI * Mth.clamp(progress * 2.4f, 0, 1)) * (1 - progress);
                float tremor = Mth.sin(age * 4.7f) * (1 - progress);
                pose.translate(tremor * 0.012f, recoil * 0.055f, 0);
                pose.mulPose(Axis.ZP.rotationDegrees(tremor * 1.6f));
                pose.scale(1 + recoil * 0.055f, 1 - recoil * 0.08f, 1 + recoil * 0.055f);
            }
            case BeatenMobState.FALLING -> {
                float progress = Mth.clamp(age / BeatenMobState.FALL_SPIN_TICKS, 0, 1);
                float eased = progress * progress * (3 - 2 * progress);
                float lift = 0.9f * Mth.clamp((eased - 0.5f) * 2, 0, 1);
                pose.translate(0, 0.18f * eased, 0);
                pose.mulPose(Axis.XP.rotationDegrees(180 * eased));
                pose.translate(0, -0.72f * eased - lift, 0);
            }
            case BeatenMobState.PRONE -> {
                pose.translate(0, 0.2f, 0);
                pose.mulPose(Axis.XP.rotationDegrees(90));
                pose.translate(0, -0.85f, 0);
            }
        }
    }
}
