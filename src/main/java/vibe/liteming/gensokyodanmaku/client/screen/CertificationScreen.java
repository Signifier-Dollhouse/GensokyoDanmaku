package vibe.liteming.gensokyodanmaku.client.screen;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellStorage;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationClientHandler;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteRequestToServer;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteToClient;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteToClient.Payment;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationStartRequestToServer;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Server certification dialog (design doc §5.2, §18): read-only health-plan
 * totals, firm quote display (server-authoritative) and start confirmation. The client never
 * declares success; every parameter is re-clamped server-side and the
 * definition is resolved from the quote cache (quoteId only).
 */
public class CertificationScreen extends Screen {
	private static final String LANG = "youkaishomecoming.cert.screen.";
	private static final int TOP = 34;
	private static final int FOOTER = 40;
	private static final int LINE_HEIGHT = 12;

	private final SpellDefinition definition;
	private final Screen parentScreen;
	private Component status = Component.translatable(LANG + "no_quote");
	private Button startButton;
	private boolean snapshotFailed;
	private int scroll, maxScroll;
	private Body body;

	private record Body(CertificationQuoteToClient quote, Component notice, Language language,
			List<FormattedCharSequence> lines, int noticeEnd, int paymentEnd) {}

	public CertificationScreen(SpellDefinition definition) {
		this(definition, null);
	}

	public CertificationScreen(SpellDefinition definition, @org.jetbrains.annotations.Nullable Screen parentScreen) {
		super(Component.translatable(LANG + "title"));
		this.definition = definition;
		this.parentScreen = parentScreen;
		CertificationClientHandler.clearPendingQuote();
	}

	@Override
	protected void init() {
		body = null; // Rewrap at the new GUI scale or window size.
		int cx = width / 2, y = height - 29;
		int w = Math.min(120, (width - 24) / 3);
		addRenderableWidget(Button.builder(Component.translatable(LANG + "request_quote"),
				b -> requestQuote()).bounds(cx - w / 2 - w - 4, y, w, 20).build());
		startButton = addRenderableWidget(Button.builder(Component.translatable(LANG + "start"),
				b -> startCertification()).bounds(cx - w / 2, y, w, 20).build());
		startButton.active = CertificationClientHandler.getPendingQuote() != null;
		addRenderableWidget(Button.builder(Component.translatable(LANG + "cancel"),
				b -> onClose()).bounds(cx - w / 2 + w + 4, y, w, 20).build());
	}

	private void requestQuote() {
		// The request id only correlates replies. The server resolves the entire spell.
		String id = definition.id.toString();
		long requestId = CertificationClientHandler.beginQuoteRequest(id);
		status = Component.translatable(LANG + "quote_requested");
		snapshotFailed = false;
		scroll = 0;
		startButton.active = false;
		GensokyoDanmaku.HANDLER.toServer(new CertificationQuoteRequestToServer(id, requestId));
	}

	private void startCertification() {
		var quote = CertificationClientHandler.getPendingQuote();
		if (quote == null) {
			status = Component.translatable(LANG + "no_quote");
			return;
		}

		boolean freshSnapshotRequired = requiresFreshSnapshot();
		// Reuse the decorative card face across definition edits unless a washed draft requires a new photo.
		String safeId = vibe.liteming.gensokyodanmaku.client.render.SpellCardTextureCache.toStorageKey(definition.id.toString());
		java.nio.file.Path file = Minecraft.getInstance().gameDirectory.toPath()
				.resolve("spell_snapshots").resolve(safeId + ".png");
		if (!freshSnapshotRequired && java.nio.file.Files.isRegularFile(file)) {
			try {
				byte[] snap = java.nio.file.Files.readAllBytes(file);
				vibe.liteming.gensokyodanmaku.client.render.SpellCardTextureCache.saveLocalSnapshot(
						CertifiedSpellStorage.snapshotHash(snap), snap);
				sendStart(new CertificationStartRequestToServer(quote.quoteId(), snap));
				onClose();
				return;
			} catch (Exception ignored) {
			}
		}

		// 本地尚无快照，进入视口取景拍照流程
		if (parentScreen instanceof vibe.liteming.gensokyodanmaku.content.spell.preview.SpellPreviewScreen previewScreen) {
			previewScreen.getViewport().setCardFrameGuideActive(true);
			byte[] snap = vibe.liteming.gensokyodanmaku.content.spell.preview.SpellSnapshotRenderer.captureSnapshot(
					previewScreen.getScene(), previewScreen.getViewport(), 0);
			if (snap != null && snap.length > 0) {
				Minecraft.getInstance().setScreen(
						new SpellCardSnapshotConfirmScreen(previewScreen, snap, () -> {
							previewScreen.getViewport().setCardFrameGuideActive(false);
							saveConfirmedSnapshot(snap);
							sendStart(new CertificationStartRequestToServer(
									quote.quoteId(), snap, freshSnapshotRequired));
						}));
				return;
			}
		}

		// Keep the quote and let the player retry; do not certify an uncaptured card face.
		snapshotFailed = true;
		scroll = 0;
		status = Component.translatable("youkaishomecoming.spell_editor.message.snapshot_failed");
	}

	private static void sendStart(CertificationStartRequestToServer request) {
		for (var chunk : request.chunks()) GensokyoDanmaku.HANDLER.toServer(chunk);
	}

	private boolean requiresFreshSnapshot() {
		var player = Minecraft.getInstance().player;
		if (player == null || definition == null || player.isCreative() || player.hasPermissions(2)) return false;
		for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
			var stack = player.getInventory().getItem(slot);
			if (stack.getItem() instanceof DynamicSpellItem
					&& !DynamicSpellItem.isComplete(stack)
					&& !CertifiedSpellValidator.isCertified(stack)
					&& definition.id.equals(DynamicSpellItem.getSpellId(stack))) {
				return DynamicSpellItem.requiresCardFaceRefresh(stack);
			}
		}
		return false;
	}

	private void saveConfirmedSnapshot(byte[] snapBytes) {
		if (snapBytes == null || snapBytes.length == 0 || definition == null) return;
		vibe.liteming.gensokyodanmaku.client.render.SpellCardTextureCache.saveLocalSnapshot(
				definition.id.toString(), snapBytes);
		vibe.liteming.gensokyodanmaku.client.render.SpellCardTextureCache.saveLocalSnapshot(
				CertifiedSpellStorage.snapshotHash(snapBytes), snapBytes);
	}

	@Override
	public void onClose() {
		if (minecraft != null) minecraft.setScreen(parentScreen);
	}

	@Override
	public void removed() {
		CertificationClientHandler.clearPendingQuote();
		super.removed();
	}

	@Override
	public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
		// The screen draws its own background; do not invoke vanilla blur.
	}

	@Override
	public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
		gui.fill(0, 0, width, height, 0xD0101010);
		var quote = CertificationClientHandler.getPendingQuote();
		startButton.active = quote != null;
		super.render(gui, mouseX, mouseY, partialTick);
		int cx = width / 2;
		gui.drawCenteredString(font, title, cx, 12, 0xFFFFFFFF);
		var error = CertificationClientHandler.getQuoteError();
		Component notice = error == null ? status : error;
		if (body == null || body.quote() != quote || body.notice() != notice || body.language() != Language.getInstance()) {
			body = layoutBody(quote, notice);
		}
		var lines = body.lines();
		int visible = Math.max(1, (height - TOP - FOOTER) / LINE_HEIGHT);
		maxScroll = Math.max(0, lines.size() - visible);
		scroll = Math.min(scroll, maxScroll);
		for (int i = scroll; i < Math.min(lines.size(), scroll + visible); i++) {
			int color = i < body.paymentEnd() ? 0xFFA0FFA0 : 0xFF9DECF9;
			if (i < body.noticeEnd()) color = error != null || snapshotFailed ? 0xFFFF9999 : 0xFFFFFFAA;
			gui.drawCenteredString(font, lines.get(i), cx, TOP + (i - scroll) * LINE_HEIGHT, color);
		}
		if (maxScroll > 0) {
			int track = visible * LINE_HEIGHT;
			int bar = Math.max(8, track * visible / lines.size());
			int y = TOP + (track - bar) * scroll / maxScroll;
			gui.fill(width - 10, TOP, width - 7, TOP + track, 0x80505050);
			gui.fill(width - 10, y, width - 7, y + bar, 0xFFB7C9FF);
		}
	}

	private Body layoutBody(CertificationQuoteToClient quote, Component notice) {
		var lines = new ArrayList<FormattedCharSequence>();
		int textWidth = Math.min(480, width - 32);
		if (quote == null || snapshotFailed) lines.addAll(font.split(notice, textWidth));
		int noticeEnd = lines.size();
		if (quote == null) {
			lines.addAll(font.split(Component.translatable(LANG + "health_source"), textWidth));
			return new Body(null, notice, Language.getInstance(), lines, noticeEnd, noticeEnd);
		}
		for (Component line : paymentLines(quote.payments())) lines.addAll(font.split(line, textWidth));
		int paymentEnd = lines.size();
		lines.addAll(font.split(Component.translatable(LANG + "summary",
				quote.durationTicks(), quote.spellHp(), quote.rewardDurationTicks(),
				String.format(Locale.ROOT, "%.2f", quote.durationTicks() <= 0 ? 0.0
						: quote.rewardDurationTicks() / (double) quote.durationTicks()),
				formatDecimal(quote.arenaHalfSize())), textWidth));
		lines.addAll(font.split(Component.translatable(LANG + "nodes",
				quote.ordinaryNodes(), quote.freeNodeCount(),
				Math.max(0, quote.ordinaryNodes() - quote.freeNodeCount()), quote.nodeCostUnits(),
				quote.experimentalNodes(), quote.operatorOnlyNodes()), textWidth));
		lines.addAll(font.split(Component.translatable(LANG + "performance",
				formatBudget(quote.maxSpawnPerTick()), formatBudget(quote.maxSpawnBudget()),
				formatBudget(quote.peakAliveUpperBound()), formatBudget(quote.maxPeakBudget())), textWidth));
		lines.addAll(font.split(Component.translatable(LANG + "performance_work",
				formatBudget(quote.projectileTicks()), formatBudget(quote.maxProjectileTicksBudget()),
				formatBudget(quote.hookExecutionUpperBound()), formatBudget(quote.maxHookExecutionsBudget())), textWidth));
		lines.addAll(font.split(Component.translatable(LANG + "budget_scale", formatDecimal(quote.budgetMultiplier())), textWidth));
		return new Body(quote, notice, Language.getInstance(), lines, noticeEnd, paymentEnd);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
		if (maxScroll == 0 || vertical == 0) return super.mouseScrolled(x, y, horizontal, vertical);
		scroll = Math.clamp(scroll - (int) Math.signum(vertical) * 2, 0, maxScroll);
		return true;
	}

	public static List<Component> paymentLines(CertificationQuoteToClient.Payments payments) {
		var lines = new ArrayList<Component>();
		lines.add(Component.translatable(LANG + "start_payment", paymentText(payments.start())));
		lines.add(payments.issue() == null ? Component.translatable(LANG + "issue_disabled")
				: Component.translatable(LANG + "issue_payment", paymentText(payments.issue())));
		lines.add(Component.translatable(LANG + "refund", paymentText(payments.start(), payments.failureRefund()),
				BigDecimal.valueOf(payments.refundRatio()).movePointRight(2).stripTrailingZeros().toPlainString() + "%"));
		if (payments.cardType() == SpellCardType.LAST_SPELL) {
			lines.add(Component.translatable(LANG + "last_spell_payment"));
		} else {
			lines.add(Component.translatable(LANG + "cast_payment", paymentText(payments.castStg()),
					paymentText(payments.castNonStg())));
			if (payments.cardType() == SpellCardType.TIMEOUT_SPELL) {
				lines.add(Component.translatable(LANG + "timeout_end"));
			}
		}
		lines.add(Component.translatable(LANG + "payment_override"));
		return lines;
	}

	private static Component paymentText(Payment payment) {
		return paymentText(payment, payment.amount());
	}

	private static Component paymentText(Payment payment, long amount) {
		return switch (payment.provider()) {
			case "youkaishomecoming:experience" -> Component.translatable(LANG + "payment.experience", amount);
			case "youkaishomecoming:bomb" -> Component.translatable(LANG + "payment.bomb",
					BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(5)).toPlainString());
			case "youkaishomecoming:points" -> Component.translatable(LANG + "payment.points", amount);
			case "youkaishomecoming:life" -> Component.translatable(LANG + "payment.life", amount);
			default -> Component.translatable(LANG + "payment.custom", amount, payment.provider(), payment.description());
		};
	}

	private static String formatDecimal(double value) {
		return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
	}

	private static String formatBudget(long value) {
		if (value >= 1_000_000_000L) return String.format(Locale.ROOT, "%.2fB", value / 1_000_000_000.0);
		if (value >= 1_000_000L) return String.format(Locale.ROOT, "%.2fM", value / 1_000_000.0);
		if (value >= 1_000L) return String.format(Locale.ROOT, "%.2fK", value / 1_000.0);
		return Long.toString(value);
	}
}
