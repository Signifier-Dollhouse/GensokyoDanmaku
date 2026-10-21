package vibe.liteming.gensokyodanmaku.client.render.danmaku;

import dev.xkmc.danmakuapi.content.render.DisplayType;
import dev.xkmc.fastprojectileapi.render.ProjectileRenderer;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;


import net.minecraft.Util;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

import java.util.function.BiFunction;
import java.util.function.Function;

public abstract class GDRenderStates extends RenderType {


	public GDRenderStates(String pName, VertexFormat pFormat, VertexFormat.Mode pMode, int pBufferSize, boolean pAffectsCrumbling, boolean pSortOnUpload, Runnable pSetupState, Runnable pClearState) {
		super(pName, pFormat, pMode, pBufferSize, pAffectsCrumbling, pSortOnUpload, pSetupState, pClearState);
	}

	protected static final ShaderStateShard DANMAKU_SHADER = new ShaderStateShard(GameRenderer::getPositionTexColorShader);
	protected static final ShaderStateShard DANMAKU_COLOR_SHADER = new ShaderStateShard(GameRenderer::getPositionColorShader);

	private static RenderType create(String name, ResourceLocation tex, boolean cull, DisplayType type, boolean noDepthWrite, boolean isLaserShell) {
		// Batch geometry without per-quad sorting. Translucent shells/cores do not
		// write depth, but remain occluded by solid world geometry.
		boolean opaque = type == DisplayType.SOLID;
		boolean noDepthWriteForLaser = isLaserShell || noDepthWrite; // shell or core
		return create(name,
				DefaultVertexFormat.POSITION_TEX_COLOR,
				VertexFormat.Mode.QUADS,
				256, true, false,
				CompositeState.builder()
						.setShaderState(DANMAKU_SHADER)
						.setTextureState(new TextureStateShard(tex, false, false))
						.setTransparencyState(switch (type) {
							case SOLID -> NO_TRANSPARENCY;
							case TRANSPARENT -> TRANSLUCENT_TRANSPARENCY;
							case ADDITIVE -> ADDITIVE_TRANSPARENCY;
						})
						.setWriteMaskState((opaque || !noDepthWriteForLaser) ? COLOR_DEPTH_WRITE : COLOR_WRITE)
						.setDepthTestState(LEQUAL_DEPTH_TEST)
						.setCullState(cull ? CULL : NO_CULL)
						.createCompositeState(false));
	}

	private static RenderType createColor(String name, boolean cull, DisplayType type, boolean noDepthWrite) {
		boolean opaque = type == DisplayType.SOLID;
		return create(name,
				DefaultVertexFormat.POSITION_COLOR,
				VertexFormat.Mode.QUADS,
				256, true, false,
				CompositeState.builder()
						.setShaderState(DANMAKU_COLOR_SHADER)
						.setTransparencyState(switch (type) {
							case SOLID -> NO_TRANSPARENCY;
							case TRANSPARENT -> TRANSLUCENT_TRANSPARENCY;
							case ADDITIVE -> ADDITIVE_TRANSPARENCY;
						})
						.setWriteMaskState((opaque || !noDepthWrite) ? COLOR_DEPTH_WRITE : COLOR_WRITE)
						.setDepthTestState(LEQUAL_DEPTH_TEST)
						.setCullState(cull ? CULL : NO_CULL)
						.createCompositeState(false));
	}

	private static RenderType createDepth(String name, ResourceLocation tex, boolean color) {
		var builder = CompositeState.builder()
				.setShaderState(color ? DANMAKU_COLOR_SHADER : DANMAKU_SHADER)
				.setTransparencyState(NO_TRANSPARENCY)
				.setWriteMaskState(DEPTH_WRITE)
				.setDepthTestState(LEQUAL_DEPTH_TEST)
				.setCullState(CULL);
		if (!color) {
			builder.setTextureState(new TextureStateShard(tex, false, false));
		}
		return create(name,
				color ? DefaultVertexFormat.POSITION_COLOR : DefaultVertexFormat.POSITION_TEX_COLOR,
				VertexFormat.Mode.QUADS,
				256, true, false,
				builder.createCompositeState(false));
	}

	private static final BiFunction<ResourceLocation, DisplayType, RenderType> DANMAKU_SPHERE =
			Util.memoize((rl, type) -> create("danmaku_sphere_" + type.getName(), rl, true, type, true, false));
	private static final Function<ResourceLocation, RenderType> DANMAKU_SPHERE_DEPTH =
			Util.memoize(rl -> createDepth("danmaku_sphere_depth", rl, false));
	private static final Function<DisplayType, RenderType> DANMAKU_COLOR_SPHERE =
			Util.memoize(type -> createColor("danmaku_color_sphere_" + type.getName(), true, type, true));
	private static final RenderType DANMAKU_COLOR_SPHERE_DEPTH =
			createDepth("danmaku_color_sphere_depth", null, true);
	private static final BiFunction<ResourceLocation, DisplayType, RenderType> LASER =
			Util.memoize((rl, type) -> create("laser_" + type.getName(), rl, true, type, false, true));
	private static final BiFunction<ResourceLocation, DisplayType, RenderType> LASER_CORE =
			Util.memoize((rl, type) -> {
				RenderType rt = create("laser_core_" + type.getName(), rl, true, type, true, false);
				// Shader packs use the normal NeoForge render-state path.
				return rt;
			});


	public static RenderType danmakuSphere(ResourceLocation rl, DisplayType type) {
		if (type == DisplayType.SOLID) type = DisplayType.TRANSPARENT;
		return DANMAKU_SPHERE.apply(rl, type);
	}

	public static RenderType danmakuSphereDepth(ResourceLocation rl) {
		return DANMAKU_SPHERE_DEPTH.apply(rl);
	}

	public static RenderType danmakuColorSphere(DisplayType type) {
		if (type == DisplayType.SOLID) type = DisplayType.TRANSPARENT;
		return DANMAKU_COLOR_SPHERE.apply(type);
	}

	public static RenderType danmakuColorSphereDepth() {
		return DANMAKU_COLOR_SPHERE_DEPTH;
	}

	public static RenderType laser(ResourceLocation rl, DisplayType type) {
		return LASER.apply(rl, type);
	}

	public static RenderType laserCore(ResourceLocation rl, DisplayType type) {
		return LASER_CORE.apply(rl, type);
	}

	public static int fading(DisplayType display, int col, ProjectileRenderer<?> renderer, SimplifiedProjectile entity) {
		if (renderer instanceof ItemBulletRenderer<?> bulletRenderer) col = bulletRenderer.renderTint(entity, col);
		double fade = Math.clamp(renderer.fading(entity), 0, 1);
		return ((int) ((col >>> 24) * fade) << 24) | (col & 0xffffff);
	}
}
