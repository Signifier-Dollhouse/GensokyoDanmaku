package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationState;
import vibe.liteming.gensokyodanmaku.content.spell.certification.SpellCertificationEntity;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import dev.xkmc.l2serial.network.SerialPacketBase;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

public record CertificationStateToClient(
		int entityId,
		String state,
		int elapsedTicks,
		int targetTicks,
		int healthTotal,
		int healthLeft,
		int segmentMaxHealth,
		int completedHealth,
		int[] healthSegments,
		@Nullable String failReason,
		boolean mine
) implements SerialPacketBase<CertificationStateToClient> {

	public static void send(SpellCertificationEntity entity, CertificationState state,
							int elapsedTicks, int targetTicks, int healthTotal,
							int healthLeft, int segmentMaxHealth, int completedHealth,
							int[] healthSegments, @Nullable String failReason) {
		ServerPlayer author = entity.controller() == null ? null : entity.controller().author();
		if (author != null) {
			GensokyoDanmaku.HANDLER.toClientPlayer(
					new CertificationStateToClient(entity.getId(), state.name(), elapsedTicks, targetTicks,
							healthTotal, healthLeft, segmentMaxHealth, completedHealth,
							healthSegments == null ? new int[0] : healthSegments.clone(), failReason, true),
					author);
		}
		if (YHModConfig.COMMON.certificationPublicRendering.get()) {
			GensokyoDanmaku.HANDLER.toTrackingPlayers(
					new CertificationStateToClient(entity.getId(), state.name(), elapsedTicks, targetTicks,
							healthTotal, healthLeft, segmentMaxHealth, completedHealth,
							healthSegments == null ? new int[0] : healthSegments.clone(), failReason, false),
					entity);
		}
	}

	@Override
	public void handle(Player player) {
		CertificationClientHandler.acceptState(entityId, state, elapsedTicks, targetTicks,
				healthTotal, healthLeft, segmentMaxHealth, completedHealth,
				healthSegments, failReason, mine);
	}
}
