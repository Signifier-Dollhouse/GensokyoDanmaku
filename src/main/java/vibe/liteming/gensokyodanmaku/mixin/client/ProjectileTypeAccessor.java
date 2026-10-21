package vibe.liteming.gensokyodanmaku.mixin.client;

import dev.xkmc.fastprojectileapi.render.ProjTypeHolder;
import dev.xkmc.fastprojectileapi.render.RenderableProjectileType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ProjTypeHolder.class, remap = false)
public interface ProjectileTypeAccessor {
	@Accessor("type") RenderableProjectileType<?, ?> gensokyoDanmaku$type();
}
