package vibe.liteming.gensokyodanmaku.mixin.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import vibe.liteming.gensokyodanmaku.client.render.BeatenLivingPose;

/** Gecko renderers do not inherit LivingEntityRenderer; keep the hook optional. */
@Pseudo
@Mixin(targets = "software.bernie.geckolib.renderer.GeoEntityRenderer", remap = false)
public abstract class BeatenGeckoRendererMixin {
    @Inject(method = "applyRotations(Lnet/minecraft/world/entity/Entity;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("RETURN"), remap = false)
    private void gensokyoDanmaku$beaten(Entity entity, PoseStack pose, float age, float yaw,
            float partialTick, float scale, CallbackInfo ci) {
        if (entity instanceof LivingEntity living) BeatenLivingPose.apply(living, pose, partialTick);
    }
}
