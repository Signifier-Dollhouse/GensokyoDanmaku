package vibe.liteming.gensokyodanmaku.content.spell.certification;


import net.minecraft.server.level.ServerPlayer;

/**
 * Idempotent No-Hit contact gateway (design doc §8, D8).
 * <p>
 * Main entry is {@code GrazeCapability.performDanmakuHit}, before invulnerability,
 * player spell bars and auto-bomb handling. All runtime bullet/laser contacts
 * use that server-authoritative path;
 * the state machine's transition to FAILED makes the gateway naturally
 * idempotent (a second contact on an already-failed trial does nothing).
 */
public final class CertificationContactGateway {

	private CertificationContactGateway() {
	}

	public static boolean tryHandleContact(ServerPlayer target) {
		var trial = CertificationManager.INSTANCE.getActiveTrial(target);
		if (trial == null || !trial.isActive()) return false;
		trial.onProjectileContact(target);
		return true;
	}
}
