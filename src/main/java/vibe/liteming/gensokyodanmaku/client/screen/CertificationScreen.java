package vibe.liteming.gensokyodanmaku.client.screen;

import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationClientHandler;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteRequestToServer;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationStartRequestToServer;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public class CertificationScreen extends Screen {

	private final SpellDefinition definition;
	private final Screen parentScreen;
	private Component status = Component.empty();

	public CertificationScreen(SpellDefinition definition) {
		this(definition, null);
	}

	public CertificationScreen(SpellDefinition definition, @Nullable Screen parentScreen) {
		super(Component.translatable("youkaishomecoming.cert.screen.title"));
		this.definition = definition;
		this.parentScreen = parentScreen;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		int y = 34;

		addRenderableWidget(Button.builder(Component.translatable(
						"youkaishomecoming.cert.screen.health_source"), b -> {
						}).bounds(cx - 160, y, 320, 20).build());
		y += 34;

		double halfSize = YHModConfig.COMMON.certificationFixedArenaHalfSize.get();
		addRenderableWidget(Button.builder(Component.translatable(
						"youkaishomecoming.cert.screen.arena_fixed", String.format(Locale.ROOT, "%.0f", halfSize)),
						b -> {
						}).bounds(cx - 160, y, 320, 20).build());
		y += 34;

		addRenderableWidget(Button.builder(Component.translatable("youkaishomecoming.cert.screen.request_quote"),
				b -> {
					status = Component.translatable("youkaishomecoming.cert.screen.requesting");
					GensokyoDanmaku.HANDLER.toServer(new CertificationQuoteRequestToServer(definition.id.toString()));
				}).bounds(cx - 160, y, 320, 20).build());
		y += 34;

		addRenderableWidget(Button.builder(Component.translatable("youkaishomecoming.cert.screen.start"),
				b -> {
					var quote = CertificationClientHandler.getPendingQuote();
					if (quote != null) {
						GensokyoDanmaku.HANDLER.toServer(new CertificationStartRequestToServer(quote.quoteId()));
						onClose();
					} else {
						status = Component.translatable("youkaishomecoming.cert.screen.no_quote");
					}
				}).bounds(cx - 160, y, 320, 20).build());
		y += 34;

		addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
				.bounds(cx - 160, y, 320, 20).build());

		GensokyoDanmaku.HANDLER.toServer(new CertificationQuoteRequestToServer(definition.id.toString()));
	}

	@Override
	public void renderBackground(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
		// No-op: 遵循 1.21+ UI 规范，禁用原版高斯模糊 (renderBlurredBackground)，由 render() 统一绘制背景
	}

	@Override
	public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
		gui.fill(0, 0, this.width, this.height, 0xD0101010);

		int cx = this.width / 2;
		gui.drawCenteredString(this.font, this.title, cx, 12, 0xFFFFFFFF);
		gui.drawCenteredString(this.font, status, cx, 120, 0xFFFFFFAA);

		var quote = CertificationClientHandler.getPendingQuote();
		if (quote != null) {
			Component durationLine = Component.translatable("youkaishomecoming.cert.screen.summary",
					quote.durationTicks(), quote.spellHp(), quote.rewardDurationTicks(),
					String.format(Locale.ROOT, "%.2f", quote.durationTicks() <= 0 ? 0.0
							: quote.rewardDurationTicks() / (double) quote.durationTicks()),
					String.format(Locale.ROOT, "%.0f", quote.arenaHalfSize()));
			Component costLine = Component.translatable("youkaishomecoming.cert.screen.cost",
					quote.startCostUnits(), String.format(Locale.ROOT, "%.1f", quote.castCostUnits() / 100.0),
					xpLevels(quote.castCostUnits()), quote.issueCostUnits(), quote.maxSpawnPerTick());
			Component nodeLine = Component.translatable("youkaishomecoming.cert.screen.nodes",
					quote.ordinaryNodes(), quote.freeNodeCount(),
					Math.max(0, quote.ordinaryNodes() - quote.freeNodeCount()), quote.nodeCostUnits(),
					quote.experimentalNodes(), quote.operatorOnlyNodes());
			Component performanceLine = Component.translatable("youkaishomecoming.cert.screen.performance",
					quote.maxSpawnPerTick(), quote.maxSpawnBudget(),
					quote.peakAliveUpperBound(), quote.maxPeakBudget(),
					quote.projectileTicks(), quote.maxProjectileTicksBudget(),
					quote.hookExecutionUpperBound(), quote.maxHookExecutionsBudget());

			int ty = this.height - 84;
			gui.drawString(this.font, durationLine, cx - 180, ty, 0xFFFFFFFF);
			ty += 14;
			gui.drawString(this.font, costLine, cx - 180, ty, 0xFFFFFFFF);
			ty += 14;
			gui.drawString(this.font, nodeLine, cx - 180, ty, 0xFFFFFFFF);
			ty += 14;
			gui.drawString(this.font, performanceLine, cx - 180, ty, 0xFFFFFFFF);
		}

		super.render(gui, mouseX, mouseY, partialTick);
	}

	private static long xpLevels(long costUnits) {
		return Math.round(costUnits / 100.0);
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(parentScreen);
		}
	}
}
