package vibe.liteming.gensokyodanmaku.content.spell.shooter;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xkmc.fastprojectileapi.render.ProjectileRenderHelper;
import dev.xkmc.fastprojectileapi.spellcircle.SpellCircleLayer;
import vibe.liteming.gensokyodanmaku.compat.ysm.YSMClientCompat;
import vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellProgressCircleRenderer;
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
		if (e instanceof dev.xkmc.fastprojectileapi.spellcircle.SpellCircleHolder sch) {
			ResourceLocation rl = sch.getSpellCircle();
			if (rl != null) {
				vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellComponent component = vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellCircleConfig.getFromConfig(rl);
				if (component != null) {
					vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellComponent.RenderHandle handle = new vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellComponent.RenderHandle(pose,
							buffer,
									vibe.liteming.gensokyodanmaku.content.spell.spellcircle.SpellRenderState.getSpell(GensokyoDanmaku.loc("textures/entities/spell_circle.png")),
							e.tickCount + pTick, light);
					pose.pushPose();
					pose.translate(0, e.getBbHeight() / 2, e.getBbWidth());
					float scale = sch.getCircleSize(pTick);
					pose.scale(scale / 16f, scale / 16f, scale / 16f);
					component.render(handle);
					SpellProgressCircleRenderer.render(pose, buffer, light, e, pTick, handle.alpha);
					pose.popPose();
				}
			}
		}
		if (YSMClientCompat.delegateRender(e, yaw, pTick, pose, buffer, light)) {
			return;
		}
		super.render(e, yaw, pTick, pose, buffer, light);
	}

	private Quaternionf cameraOrientation() {
		// no override
		return entityRenderDispatcher.cameraOrientation();
	}

	@Override
	public ResourceLocation getTextureLocation(T pEntity) {
		return TEX;
	}

}
