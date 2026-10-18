package vibe.liteming.gensokyodanmaku.events;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.ICancellableEvent;

public class DanmakuLastHitEvent extends PlayerEvent implements ICancellableEvent {

	private final LivingEntity e;

	public DanmakuLastHitEvent(Player player, LivingEntity e) {
		super(player);
		this.e = e;
	}

	public LivingEntity getAttacker() {
		return e;
	}

}
