package vibe.liteming.gensokyodanmaku.content.spell.shooter;

import com.mojang.blaze3d.vertex.PoseStack;
import vibe.liteming.gensokyodanmaku.compat.ysm.YSMClientCompat;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

public class ShooterRenderer<T extends ShooterEntity> extends EntityRenderer<T> {

	public static final ResourceLocation TEX = ResourceLocation.fromNamespaceAndPath(GensokyoDanmaku.MODID, "textures/entities/rumia.png");

	public ShooterRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
	}

	@Override
	public void render(T e, float yaw, float pTick, PoseStack pose, MultiBufferSource buffer, int light) {
		vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellCircleWorldRenderer.renderEntityCircle(
				pose, buffer, light, e, pTick, cameraOrientation());
		if (YSMClientCompat.delegateRender(e, yaw, pTick, pose, buffer, light)) {
			return;
		}
		super.render(e, yaw, pTick, pose, buffer, light);
	}

	private Quaternionf cameraOrientation() {
		return entityRenderDispatcher.cameraOrientation();
	}

	@Override
	public ResourceLocation getTextureLocation(T pEntity) {
		return TEX;
	}

}
