package vibe.liteming.gensokyodanmaku.compat.ysm;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.client.renderer.MultiBufferSource;

public final class YsmProjectileRenderBridge {
	private YsmProjectileRenderBridge() {}
	public static boolean delegateProjectileRender(SimplifiedProjectile projectile, float yaw, float tick, PoseStack pose, MultiBufferSource buffer, int light) {
		return false;
	}
}
