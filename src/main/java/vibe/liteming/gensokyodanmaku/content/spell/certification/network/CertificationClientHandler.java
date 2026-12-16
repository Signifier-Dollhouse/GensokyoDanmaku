package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationState;
import net.minecraft.Util;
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
		public ClientTrialState {
			healthSegments = healthSegments == null ? new int[0] : healthSegments.clone();
		}

		@Override
		public int[] healthSegments() {
			return healthSegments.clone();
		}

		public boolean active() {
			return state == CertificationState.PREPARE || state == CertificationState.ACTIVE;
		}
	}

	private static final Map<Integer, ClientTrialState> STATES = new HashMap<>();
	private static final Map<Integer, Integer> RECEIVED_TICKS = new HashMap<>();
	@Nullable private static ClientTrialState myState;
	@Nullable private static CertificationQuoteToClient pendingQuote;
	@Nullable private static String requestedSpell;
	@Nullable private static Component quoteError;
	private static long requestId;
	private static final long TERMINAL_DISPLAY_MILLIS = 5_000;
	private static long successDisplayUntil;
	private static long failureDisplayUntil;

	private CertificationClientHandler() {}

	public static long beginQuoteRequest(String spellId) {
		clearPendingQuote();
		requestedSpell = spellId;
		return ++requestId;
	}

	private static boolean awaiting(String spellId, long id) {
		return requestedSpell != null && requestedSpell.equals(spellId) && id == requestId;
	}

	public static void acceptQuote(CertificationQuoteToClient quote) {
		if (!awaiting(quote.spellId(), quote.requestId())) return;
		requestedSpell = null;
		pendingQuote = quote;
	}

	public static void rejectQuote(String spellId, long id, String reasonKey) {
		if (!awaiting(spellId, id)) return;
		requestedSpell = null;
		quoteError = Component.translatable("youkaishomecoming.cert.quote_fail", Component.translatable(reasonKey));
	}

	@Nullable
	public static Component getQuoteError() {
		return quoteError;
	}

	@Nullable
	public static CertificationQuoteToClient getPendingQuote() {
		return pendingQuote;
	}

	public static void clearPendingQuote() {
		requestedSpell = null;
		quoteError = null;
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
			boolean sameTrial = myState != null && myState.entityId() == entityId;
			boolean wasSuccess = sameTrial && myState.state() == CertificationState.SUCCESS;
			boolean wasFailure = sameTrial && isFailure(myState.state());
			myState = clientState;
			if (state == CertificationState.SUCCESS && !wasSuccess) {
				successDisplayUntil = Util.getMillis() + TERMINAL_DISPLAY_MILLIS;
				failureDisplayUntil = 0;
			} else if (isFailure(state) && !wasFailure) {
				failureDisplayUntil = Util.getMillis() + TERMINAL_DISPLAY_MILLIS;
				successDisplayUntil = 0;
			} else if (state != CertificationState.SUCCESS) {
				successDisplayUntil = 0;
				if (!isFailure(state)) failureDisplayUntil = 0;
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
		return myState != null && myState.state() == CertificationState.SUCCESS
				&& Util.getMillis() < successDisplayUntil;
	}

	public static boolean shouldShowFailure() {
		return myState != null && isFailure(myState.state())
				&& Util.getMillis() < failureDisplayUntil;
	}

	private static boolean isFailure(@Nullable CertificationState state) {
		return state == CertificationState.FAILED || state == CertificationState.SYSTEM_ERROR;
	}

	public static void clear() {
		STATES.clear();
		RECEIVED_TICKS.clear();
		successDisplayUntil = 0;
		failureDisplayUntil = 0;
		myState = null;
		clearPendingQuote();
	}
}
