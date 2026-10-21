package vibe.liteming.gensokyodanmaku.content.spell.preview;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;

/**
 * 离屏纯净渲染器：在 84x128 独立的 FrameBuffer (TextureTarget) 中
 * 按照当前视口相机矩阵渲染纯净弹幕场景，并合成卡牌边框遮罩，导出 PNG 字节流。
 */
@OnlyIn(Dist.CLIENT)
public final class SpellSnapshotRenderer {

	private static final int WIDTH = SpellCardFrameGenerator.CARD_WIDTH;
	private static final int HEIGHT = SpellCardFrameGenerator.CARD_HEIGHT;

	private SpellSnapshotRenderer() {
	}

	/**
	 * 拍摄 84x128 符卡卡面快照并导出为 PNG 二进制。
	 */
	@Nullable
	public static byte[] captureSnapshot(VirtualSpellScene scene, OrthographicViewport viewport, float partialTick) {
		RenderSystem.assertOnRenderThread();
		Minecraft mc = Minecraft.getInstance();
		MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
		// Submit GUI vertices to their own target before changing any camera/FBO state.
		buffer.endBatch();
		Matrix4f savedProjection = new Matrix4f(RenderSystem.getProjectionMatrix());
		var savedSorting = RenderSystem.getVertexSorting();
		int savedDrawTarget = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
		int savedReadTarget = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
		int[] savedViewport = new int[4];
		GL11.glGetIntegerv(GL11.GL_VIEWPORT, savedViewport);
		boolean savedScissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
		boolean savedDepthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		boolean savedDepthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		RenderSystem.getModelViewStack().pushMatrix().identity();
		RenderSystem.applyModelViewMatrix();
		RenderTarget target = null;
		NativeImage rawSnapshot = null;
		NativeImage frame = null;
		NativeImage result = null;

		try {
			RenderSystem.disableScissor();
			RenderSystem.depthMask(true);
			// 1. 创建 84x128 TextureTarget 离屏缓冲
			target = new TextureTarget(WIDTH, HEIGHT, true, Minecraft.ON_OSX);
			target.setClearColor(0.1f, 0.1f, 0.18f, 1.0f); // 类似视口的深蓝紫黑底色
			target.clear(Minecraft.ON_OSX);

			// 2. 绑定离屏目标并设置正交投影
			target.bindWrite(true);
			RenderSystem.viewport(0, 0, WIDTH, HEIGHT);

			Matrix4f ortho = new Matrix4f().setOrtho(
					-WIDTH / 2.0f, WIDTH / 2.0f,
					-HEIGHT / 2.0f, HEIGHT / 2.0f,
					-1000.0f, 3000.0f);
			RenderSystem.setProjectionMatrix(ortho, com.mojang.blaze3d.vertex.VertexSorting.ORTHOGRAPHIC_Z);

			PoseStack poseStack = new PoseStack();
			poseStack.pushPose();

			// 按照整个视口画面范围进行长边裁切 (Center-Crop to 84:128) 并等比缩放填满快照
			int viewW = Math.max(1, viewport.getWidth());
			int viewH = Math.max(1, viewport.getHeight());
			float scaleFactor = Math.max((float) WIDTH / viewW, (float) HEIGHT / viewH);
			float snapZoom = viewport.getZoom() * scaleFactor;

			poseStack.scale(snapZoom, -snapZoom, snapZoom);
			poseStack.translate(-viewport.getViewX(), -viewport.getViewY(), 0);

			float xRot = viewport.currentXRot();
			float yRot = viewport.currentYRot();
			ViewAngle.applyRotation(poseStack, xRot, yRot);

			Quaternionf previewOrientation = ViewAngle.computeOrientation(xRot, yRot);
			// cameraOrientationOverride

			RenderSystem.enableDepthTest();
			RenderSystem.depthMask(true);

			EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();

			// 3. 渲染施法者魔法阵（如有）
			OrthographicViewport.renderPreviewCaster(scene, poseStack, buffer, partialTick, previewOrientation);

			// 4. 渲染纯净实体与弹幕（包含延迟弹幕队列）
			Quaternionf savedOrientationSnap = CameraOrientationHelper.get(dispatcher);
			Quaternionf billboardOrientationSnap = new Quaternionf()
					.mul(com.mojang.math.Axis.YP.rotationDegrees(-yRot))
					.mul(com.mojang.math.Axis.XP.rotationDegrees(-xRot));
			CameraOrientationHelper.set(dispatcher, billboardOrientationSnap);
			try {
				for (Entity entity : scene.getHolder().getLocalEntities()) {
					// Use the same interpolation and projectile rendering entry as the live viewport.
					OrthographicViewport.renderEntity(dispatcher, entity, poseStack, buffer, partialTick);
				}
			} finally {
				CameraOrientationHelper.set(dispatcher, savedOrientationSnap);
			}

			// 关键：冲刷弹幕专用预览渲染队列
			OrthographicViewport.flushDanmakuQueue(buffer);
			buffer.endBatch();
			poseStack.popPose();

			// 5. 抓取 FBO 像素到 NativeImage
			rawSnapshot = new NativeImage(WIDTH, HEIGHT, false);
			RenderSystem.bindTexture(target.getColorTextureId());
			rawSnapshot.downloadTexture(0, false);
			// 保持正向（PoseStack 的 -snapZoom 已适配 GUI 方向）

			// 6. 读取边框并在 CPU 侧进行 Alpha 混合覆盖合成
			frame = SpellCardFrameGenerator.getOrCreateFrame();
			result = new NativeImage(WIDTH, HEIGHT, false);

			for (int py = 0; py < HEIGHT; py++) {
				for (int px = 0; px < WIDTH; px++) {
					int frameColor = frame.getPixelRGBA(px, py);
					int frameA = (frameColor >>> 24) & 0xFF;

					if (frameA == 255) {
						// 纯色边框完全覆盖
						result.setPixelRGBA(px, py, frameColor);
					} else if (frameA == 0) {
						// 视窗内部透出快照画面
						result.setPixelRGBA(px, py, rawSnapshot.getPixelRGBA(px, py));
					} else {
						// 半透明羽化区域进行 Alpha 混合 (NativeImage 为 ABGR 存储)
						int snapColor = rawSnapshot.getPixelRGBA(px, py);
						float alpha = frameA / 255.0f;
						float invA = 1.0f - alpha;

						int r = (int) (((frameColor) & 0xFF) * alpha + ((snapColor) & 0xFF) * invA);
						int g = (int) (((frameColor >>> 8) & 0xFF) * alpha + ((snapColor >>> 8) & 0xFF) * invA);
						int b = (int) (((frameColor >>> 16) & 0xFF) * alpha + ((snapColor >>> 16) & 0xFF) * invA);
						int blended = (0xFF << 24) | (b << 16) | (g << 8) | r;
						result.setPixelRGBA(px, py, blended);
					}
				}
			}

			// 7. 导出为 PNG 字节流
			return result.asByteArray();

		} catch (Exception e) {
			GensokyoDanmaku.LOGGER.error("Failed to capture spell card snapshot", e);
			return null;
		} finally {
			if (target != null) target.destroyBuffers();
			if (rawSnapshot != null) rawSnapshot.close();
			if (frame != null) frame.close();
			if (result != null) result.close();
			GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, savedDrawTarget);
			GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, savedReadTarget);
			RenderSystem.viewport(savedViewport[0], savedViewport[1], savedViewport[2], savedViewport[3]);
			RenderSystem.setProjectionMatrix(savedProjection, savedSorting);
			RenderSystem.getModelViewStack().popMatrix();
			RenderSystem.applyModelViewMatrix();
			RenderSystem.depthMask(savedDepthMask);
			if (savedDepthTest) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
			if (savedScissor) GlStateManager._enableScissorTest();
		}
	}
}
