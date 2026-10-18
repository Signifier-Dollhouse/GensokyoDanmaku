package vibe.liteming.gensokyodanmaku.compat.stg.control;

import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public record ClassicControlRequestToServer(int action) implements SerialPacketBase<ClassicControlRequestToServer> {

	public static final int TOGGLE_MODE = 0;
	public static final int NON_SPELL_ON = 1;
	public static final int NON_SPELL_OFF = 2;
	public static final int CAST_NEXT_SPELL = 3;
	public static final int TOGGLE_COMBAT = 4;

	@Override
	public void handle(Player player) {
		if (player instanceof ServerPlayer sp) {
			ClassicControlService.handleInput(sp, action);
		}
	}
}
