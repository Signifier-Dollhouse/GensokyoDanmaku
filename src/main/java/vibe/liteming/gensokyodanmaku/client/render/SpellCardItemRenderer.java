package vibe.liteming.gensokyodanmaku.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCardRank;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator;
import vibe.liteming.gensokyodanmaku.content.spell.preview.SpellCardFrameGenerator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.NeoForgeRenderTypes;
import org.joml.Matrix4f;

/**
 * Custom 84x128 double-sided spell card item renderer (BEWLR).
 */
@OnlyIn(Dist.CLIENT)
public class SpellCardItemRenderer extends BlockEntityWithoutLevelRenderer {

	public static final SpellCardItemRenderer INSTANCE = new SpellCardItemRenderer();

	public SpellCardItemRenderer() {
		super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
	}

	@Override
	public void renderByItem(ItemStack stack, ItemDisplayContext transformType,
							 PoseStack poseStack, MultiBufferSource buffer,
							 int packedLight, int packedOverlay) {
		renderCard(stack, transformType, poseStack, buffer, true, 1.0f);
	}

	/** Draws the existing spell-card face at the caller world-space origin. */
	public void renderPresentation(ItemStack stack, PoseStack poseStack, MultiBufferSource buffer, float alpha) {
		renderCard(stack, ItemDisplayContext.NONE, poseStack, buffer, false, Mth.clamp(alpha, 0.0f, 1.0f));
	}

	private void renderCard(ItemStack stack, ItemDisplayContext transformType,
			PoseStack poseStack, MultiBufferSource buffer, boolean applyItemTransform, float alpha) {
		String hash = CertifiedSpellValidator.getCertifiedHash(stack);
		ResourceLocation textureLoc = hash != null && !hash.isBlank()
				? SpellCardTextureCache.getOrRequestCertified(hash)
				: null;

		if (textureLoc == null) {
			var id = DynamicSpellItem.getSpellId(stack);
			if (id != null) {
				textureLoc = SpellCardTextureCache.getLocalBySpellId(id);
			}
		}

		SpellCardRank rank = DynamicSpellItem.getRank(stack);
		ResourceLocation defaultCardTex = SpellCardFrameGenerator.getOrCreateDefaultCardTexture(rank);
		ResourceLocation cardTexture = textureLoc != null ? textureLoc : defaultCardTex;
		ResourceLocation frameTexture = textureLoc != null
				? SpellCardFrameGenerator.getOrCreateFrameTexture(rank)
				: null;

		poseStack.pushPose();

		float w = 84f / 128f * 0.5f;
		float h = 0.5f;
		float thickness = 0.005f;

		if (!applyItemTransform) {
			// World presentation already supplies a centered origin and scale.
		} else if (transformType == ItemDisplayContext.GUI) {
			poseStack.translate(0.5, 0.5, 0.0);
			poseStack.scale(0.95f, 0.95f, 0.95f);
		} else if (transformType == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND) {
			poseStack.translate(0.58, 0.7, 0.35);
			poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(270));
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-70));
			poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-50));
			poseStack.scale(0.7f, 0.7f, 0.7f);
		} else if (transformType == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
			poseStack.translate(0.42, 0.62, 0.35);
			poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(270));
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(80));
			poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(40));
			poseStack.scale(0.7f, 0.7f, 0.7f);
		} else if (transformType == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) {
			poseStack.translate(0.5, 0.55, 0.5);
			poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(20));
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-85));
			poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-45));
			poseStack.scale(0.55f, 0.55f, 0.55f);
		} else if (transformType == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
			poseStack.translate(0.5, 0.55, 0.5);
			poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(20));
			poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(85));
			poseStack.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(45));
			poseStack.scale(0.55f, 0.55f, 0.55f);
		} else if (transformType == ItemDisplayContext.GROUND) {
			poseStack.translate(0.5, 0.3, 0.5);
			poseStack.scale(0.5f, 0.5f, 0.5f);
		} else if (transformType == ItemDisplayContext.FIXED) {
			poseStack.translate(0.5, 0.5, 0.5);
			poseStack.scale(0.7f, 0.7f, 0.7f);
		} else {
			poseStack.translate(0.5, 0.5, 0.5);
			poseStack.scale(0.6f, 0.6f, 0.6f);
		}

		RenderType cardRenderType = NeoForgeRenderTypes.getUnlitTranslucent(cardTexture, false);
		VertexConsumer frontBuilder = buffer.getBuffer(cardRenderType);
		Matrix4f mat = poseStack.last().pose();

		int color = (textureLoc == null) ? DynamicSpellItem.getColor(stack).argb() : 0xFFFFFFFF;
		int a = Math.round(((color >>> 24) & 0xFF) * alpha);
		int r = (color >>> 16) & 0xFF;
		int g = (color >>> 8) & 0xFF;
		int b = color & 0xFF;

		quadColor(frontBuilder, poseStack.last(), -w, w, -h, h, thickness, 0, 1, 0, 1,
				LightTexture.FULL_BRIGHT, r, g, b, a, 1);

		VertexConsumer backBuilder = buffer.getBuffer(cardRenderType);
		quadColor(backBuilder, poseStack.last(), w, -w, -h, h, -thickness, 0, 1, 0, 1,
				LightTexture.FULL_BRIGHT, r, g, b, a, -1);

		if (frameTexture != null) {
			RenderType frameRenderType = NeoForgeRenderTypes.getUnlitTranslucent(frameTexture, false);
			VertexConsumer frameBuilder = buffer.getBuffer(frameRenderType);
			float frameOffset = 0.0005f;
			int frameAlpha = Math.round(255 * alpha);
			quadColor(frameBuilder, poseStack.last(), -w, w, -h, h, thickness + frameOffset,
					0, 1, 0, 1, LightTexture.FULL_BRIGHT, 255, 255, 255, frameAlpha, 1);
			quadColor(frameBuilder, poseStack.last(), w, -w, -h, h, -thickness - frameOffset,
					0, 1, 0, 1, LightTexture.FULL_BRIGHT, 255, 255, 255, frameAlpha, -1);
		}

		poseStack.popPose();
	}

	private static void quadColor(VertexConsumer builder, PoseStack.Pose pose,
								 float minX, float maxX, float minY, float maxY, float z,
								 float minU, float maxU, float minV, float maxV, int light,
								 int r, int g, int b, int a, float nz) {
		Matrix4f mat = pose.pose();
		builder.addVertex(mat, minX, minY, z).setColor(r, g, b, a).setUv(minU, maxV)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, nz);
		builder.addVertex(mat, maxX, minY, z).setColor(r, g, b, a).setUv(maxU, maxV)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, nz);
		builder.addVertex(mat, maxX, maxY, z).setColor(r, g, b, a).setUv(maxU, minV)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, nz);
		builder.addVertex(mat, minX, maxY, z).setColor(r, g, b, a).setUv(minU, minV)
				.setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 0, nz);
	}
}
