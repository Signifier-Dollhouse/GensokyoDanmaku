package vibe.liteming.gensokyodanmaku.content.spell.item;

import dev.xkmc.danmakuapi.content.spell.item.ItemSpell;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.util.Wrappers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.mixin.ItemSpellCacheAccessor;

/** Original YH player-spell clock and target fallback over the API-owned ticker/cache data. */
@SerialClass
public class PlayerItemSpell extends ItemSpell {

	@Override
	public void start(LivingEntity entity, @Nullable LivingEntity target) {
		super.start(entity, target);
		if (entity instanceof Player player) {
			dir = GrazeHelper.getAimDirection(player);
			updateTargetPosition(player, target);
		}
	}

	@Override
	public boolean tick(LivingEntity entity) {
		if (!(entity instanceof ServerPlayer player)) return true;
		var data = (ItemSpellCacheAccessor) this;
		var target = data.gensokyoDanmaku$getTarget(player.serverLevel());
		updateTargetPosition(player, target);
		holder = new PlayerHolder(player, dir, this, target);
		data.gensokyoDanmaku$getTickers().removeIf(e -> e.tick(holder, Wrappers.cast(this)));
		data.gensokyoDanmaku$getCache().removeIf(e -> !e.isValid());
		return data.gensokyoDanmaku$getTickers().isEmpty();
	}

	private void updateTargetPosition(Player player, @Nullable LivingEntity target) {
		targetPos = target != null ? target.position().add(0, target.getBbHeight() / 2, 0)
				: player.position().add(0, player.getBbHeight() / 2, 0)
						.add(dir.scale(GrazeHelper.SPELL_TARGET_RANGE));
	}
}
