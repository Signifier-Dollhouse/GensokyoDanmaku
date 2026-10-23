package vibe.liteming.gensokyodanmaku.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import vibe.liteming.gensokyodanmaku.client.render.BeatenLivingPose;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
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
		BeatenLivingPose.apply(entity, poseStack, partialTick);
	}
}
