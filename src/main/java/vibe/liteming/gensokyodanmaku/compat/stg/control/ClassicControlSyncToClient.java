package vibe.liteming.gensokyodanmaku.compat.stg.control;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.world.entity.player.Player;

public record ClassicControlSyncToClient(boolean enabled, int notice) implements SerialPacketBase<ClassicControlSyncToClient> {

	public static final int NOTICE_NONE = 0;
	public static final int NOTICE_ENABLED = 1;
	public static final int NOTICE_DISABLED = 2;
	public static final int NOTICE_AVAILABLE = 3;

	public ClassicControlSyncToClient(boolean enabled) {
		this(enabled, NOTICE_NONE);
	}

	@Override
	public void handle(Player player) {
		ClassicControlClient.setEnabled(enabled, notice);
	}
}
