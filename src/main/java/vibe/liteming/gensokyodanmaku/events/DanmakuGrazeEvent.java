package vibe.liteming.gensokyodanmaku.events;

import dev.xkmc.fastprojectileapi.entity.GrazingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.bus.api.ICancellableEvent;

public class DanmakuGrazeEvent extends PlayerEvent implements ICancellableEvent {

	private final GrazingEntity e;

	public DanmakuGrazeEvent(Player player, GrazingEntity e) {
		super(player);
		this.e = e;
	}

	public GrazingEntity getDanmaku() {
		return e;
	}

}
