package vibe.liteming.gensokyodanmaku.mixin;

import dev.xkmc.danmakuapi.content.spell.item.ItemSpell;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.danmakuapi.content.spell.spellcard.Ticker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.ArrayList;

/** The API owns the cache; GD restores the original spell-switch clear operation. */
@Mixin(ItemSpell.class)
public interface ItemSpellCacheAccessor {
    @Accessor("cache") List<SimplifiedProjectile> gensokyoDanmaku$getCache();
    @Accessor("tickers") ArrayList<Ticker<?>> gensokyoDanmaku$getTickers();
    @Invoker("getTarget") LivingEntity gensokyoDanmaku$getTarget(ServerLevel level);
}
