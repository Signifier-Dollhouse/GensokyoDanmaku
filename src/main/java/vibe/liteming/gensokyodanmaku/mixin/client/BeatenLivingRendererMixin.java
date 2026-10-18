package vibe.liteming.gensokyodanmaku.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import vibe.liteming.gensokyodanmaku.init.registrate.YHEffects;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Model-only fallback: leave nameplates, shadows and physical dimensions untouched. */
@Mixin(LivingEntityRenderer.class)
public abstract class BeatenLivingRendererMixin {
	@Inject(method = "setupRotations", at = @At("RETURN"))
	private void gensokyoDanmaku$beaten(LivingEntity entity, PoseStack poseStack,
			float bob, float bodyRotation, float partialTick, float scale, CallbackInfo ci) {
		if (entity instanceof Mob && entity.deathTime == 0 && entity.hasEffect(YHEffects.BEATEN.holder())) {
			poseStack.mulPose(Axis.ZP.rotationDegrees(90));
		}
	}
}
