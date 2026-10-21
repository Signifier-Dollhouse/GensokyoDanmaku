package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.content.spell.item.ItemSpell;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** The API owns the cache; GD restores the original spell-switch clear operation. */
@Mixin(ItemSpell.class)
public interface ItemSpellCacheAccessor {
    @Accessor("cache") List<SimplifiedProjectile> gensokyoDanmaku$getCache();
}
