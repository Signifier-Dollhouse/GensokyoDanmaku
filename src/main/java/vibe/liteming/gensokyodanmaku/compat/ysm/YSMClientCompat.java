package vibe.liteming.gensokyodanmaku.compat.ysm;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;

public final class YSMClientCompat {
	private YSMClientCompat() {}
	public static java.util.List<String> loadedAnimationNames(String model) { return java.util.Collections.emptyList(); }
	public static java.util.List<String> loadedTextureNames(String model) { return java.util.Collections.emptyList(); }
	public static boolean isLoaded() { return false; }
	public static boolean isDelegatingRender() { return false; }
	public static void register() {}
	public static boolean delegateRender(LivingEntity entity, float yaw, float tick, PoseStack pose, MultiBufferSource buffer, int light) {
		return false;
	}
}
