package vibe.liteming.gensokyodanmaku.content.spell.spellcircle;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

import java.util.function.Function;

/** Circle strokes require vertex RGB and alpha, including resource/life fades. */
@OnlyIn(Dist.CLIENT)
public final class SpellRenderState extends RenderStateShard {

	private static final Function<ResourceLocation, RenderType> SPELL = Util.memoize(id -> RenderType.create(
			"gd_spell_blend", DefaultVertexFormat.POSITION_TEX_COLOR,
			VertexFormat.Mode.QUADS, 256, true, true,
			RenderType.CompositeState.builder()
					// FastProjectileAPI 3.1.0 uses POSITION_TEX_SHADER, which ignores Color.
					.setShaderState(new ShaderStateShard(GameRenderer::getPositionTexColorShader))
					.setTextureState(new TextureStateShard(id, false, false))
					.setCullState(NO_CULL)
					.setTransparencyState(TRANSLUCENT_TRANSPARENCY)
					.createCompositeState(false)));

	public static RenderType getSpell(ResourceLocation texture) {
		return SPELL.apply(texture);
	}

	private SpellRenderState() {
		super("gd_spell_blend", () -> {}, () -> {});
	}
}
