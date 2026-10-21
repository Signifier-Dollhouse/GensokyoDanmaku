package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationState;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public final class CertificationClientHandler {

	public record ClientTrialState(
			int entityId,
			CertificationState state,
			int elapsedTicks,
			int targetTicks,
			int healthTotal,
			int healthLeft,
			int segmentMaxHealth,
			int completedHealth,
			int[] healthSegments,
			@Nullable String failReason,
			boolean mine
	) {
		public boolean active() {
			return state == CertificationState.PREPARE || state == CertificationState.ACTIVE;
		}
	}

	private static final Map<Integer, ClientTrialState> STATES = new HashMap<>();
	private static final Map<Integer, Integer> RECEIVED_TICKS = new HashMap<>();
	@Nullable private static ClientTrialState myState;
	@Nullable private static CertificationQuoteToClient pendingQuote;
	private static long lastResultTime;

	private CertificationClientHandler() {}

	public static void acceptQuote(CertificationQuoteToClient quote) {
		pendingQuote = quote;
	}

	@Nullable
	public static CertificationQuoteToClient getPendingQuote() {
		return pendingQuote;
	}

	public static void clearPendingQuote() {
		pendingQuote = null;
	}

	public static void acceptState(int entityId, String stateName, int elapsedTicks, int targetTicks,
								   int healthTotal, int healthLeft, int segmentMaxHealth, int completedHealth,
								   int[] healthSegments, @Nullable String failReason, boolean mine) {
		CertificationState state;
		try {
			state = CertificationState.valueOf(stateName);
		} catch (Exception e) {
			state = CertificationState.DRAFT;
		}
		var clientState = new ClientTrialState(entityId, state, elapsedTicks, targetTicks,
				healthTotal, healthLeft, segmentMaxHealth, completedHealth,
				healthSegments, failReason, mine);
		STATES.put(entityId, clientState);
		var player = Minecraft.getInstance().player;
		RECEIVED_TICKS.put(entityId, player == null ? 0 : player.tickCount);
		if (mine) {
			myState = clientState;
			if (state == CertificationState.SUCCESS || state == CertificationState.FAILED || state == CertificationState.SYSTEM_ERROR) {
				lastResultTime = System.currentTimeMillis();
			}
		}
	}

	public static void acceptReward(String definitionHash, String spellName) {
		var mc = Minecraft.getInstance();
		if (mc.player != null) {
			mc.player.displayClientMessage(Component.translatable("youkaishomecoming.cert.success"), false);
		}
	}

	@Nullable
	public static ClientTrialState getState(int entityId) {
		return STATES.get(entityId);
	}

	public static int getReceivedTick(int entityId) {
		return RECEIVED_TICKS.getOrDefault(entityId, 0);
	}

	@Nullable
	public static ClientTrialState getMyState() {
		return myState;
	}

	public static boolean shouldShowSuccess() {
		return System.currentTimeMillis() - lastResultTime < 5000;
	}

	public static boolean shouldShowFailure() {
		return System.currentTimeMillis() - lastResultTime < 5000;
	}

	public static void clear() {
		STATES.clear();
		RECEIVED_TICKS.clear();
		myState = null;
		pendingQuote = null;
	}
}
