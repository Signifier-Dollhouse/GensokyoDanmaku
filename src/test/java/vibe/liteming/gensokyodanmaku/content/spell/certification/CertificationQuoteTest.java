package vibe.liteming.gensokyodanmaku.content.spell.certification;

import com.electronwill.nightconfig.core.CommentedConfig;
import dev.xkmc.l2serial.serialization.codec.CodecAdaptor;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.locale.Language;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.IConfigSpec;
import sun.misc.Unsafe;
import vibe.liteming.gensokyodanmaku.client.screen.CertificationScreen;
import vibe.liteming.gensokyodanmaku.compat.stg.YHStgApi;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellItemCost;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysis;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellDraftBudget;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationClientHandler;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteErrorToClient;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteRequestToServer;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteToClient;
import vibe.liteming.gensokyodanmaku.content.spell.certification.network.CertificationQuoteToClient.Payments;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.spell.payment.*;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;

/** Exercises the server price, L2Serial wire format, localized screen text and payment receipts together. */
public final class CertificationQuoteTest {
	private static int checks;
	private static final class Player extends ServerPlayer {
		private Player() { super(null, null, null, null); }
		@Override public void giveExperienceLevels(int levels) { experienceLevel += levels; }
	}

	public static void run(Unsafe unsafe, BiFunction<SpellCardType, Integer, SpellHealthPlan> plans) throws Exception {
		// No game server, mod discovery or config files are needed for this test process.
		if (ModList.get() == null) {
			var mods = ModList.of(List.of(), List.of());
			var setLoaded = ModList.class.getDeclaredMethod("setLoadedMods", List.class);
			setLoaded.setAccessible(true);
			setLoaded.invoke(mods, List.of());
		}
		var player = (Player) unsafe.allocateInstance(Player.class);
		var config = CommentedConfig.inMemory();
		YHModConfig.COMMON_SPEC.correct(config);
		// NeoForge seals ILoadedConfig to this package-private record.
		var loaded = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(
				CommentedConfig.class, Path.class, net.neoforged.fml.config.ModConfig.class);
		loaded.setAccessible(true);
		YHModConfig.COMMON_SPEC.acceptConfig((IConfigSpec.ILoadedConfig) loaded.newInstance(config, null, null));
		var original = Language.getInstance();
		// Isolate only attachment lookup and packet delivery. Keep real resource conversion and accounting.
		var resources = new GrazeCapability() { @Override public void sync() {} };
		resources.init(player);
		var holder = GrazeCapability.class.getField("HOLDER");
		var oldHolder = GrazeCapability.HOLDER;
		unsafe.putObject(unsafe.staticFieldBase(holder), unsafe.staticFieldOffset(holder), new GrazeCapability.HolderProxy() {
			@Override public GrazeCapability get(net.minecraft.world.entity.player.Player who) {
				if (who != player) throw new AssertionError("wrong payer");
				return resources;
			}
		});
		try {
			Language.inject(language("en_us"));
			var normal = plans.apply(SpellCardType.NORMAL, 100);
			var id = normal.rootDefinition().id.toString();
			var request = roundTrip(CertificationQuoteRequestToServer.class,
					new CertificationQuoteRequestToServer(id, CertificationClientHandler.beginQuoteRequest(id)));
			var error = roundTrip(CertificationQuoteErrorToClient.class, new CertificationQuoteErrorToClient(
					request.spellId(), request.requestId(), YHLangData.CERT_QUOTE_MISSING_DRAFT.key()));
			error.handle(player);
			check(CertificationClientHandler.getQuoteError().getString().contains("Hold an unfinished spell card"),
					"localized server rejection");
			long retry = CertificationClientHandler.beginQuoteRequest(id);
			error.handle(player);
			var response = roundTrip(CertificationQuoteToClient.class, new CertificationQuoteToClient(player, retry, price(player, normal, false)));
			response.handle(player);
			check(CertificationClientHandler.getPendingQuote() == response && CertificationClientHandler.getQuoteError() == null,
					"late rejection cannot invalidate retry");
			var basic = cast(player, price(player, normal, false), 100, 5, 5, "1 BOMB");
			check(basic.issue() == null && lines(basic).get(1).contains("No fee"), "free issuance");
			check(basic.start().amount() == 5 && basic.failureRefund() == 2 && basic.refundRatio() == 0.5,
					"default entry and rounded refund");
			YHModConfig.COMMON.spellDraftExcessNodeCostUnits.set(1L);
			var rounded = cast(player, price(player, normal, true), 101, 6, 6, "1.2 BOMB");
			var timed = cast(player, price(player, plans.apply(SpellCardType.TIMEOUT_SPELL, 200), false), 200, 5, 10, "1 BOMB");
			cast(player, price(player, plans.apply(SpellCardType.TIMEOUT_SPELL, 480), false), 480, 6, 24, "1.2 BOMB");
			check(lines(timed).get(4).contains("1 extra BOMB") && lines(timed).get(4).contains("LIFE is unchanged"),
					"timeout end is separate from cast cost");
			YHModConfig.COMMON.timeoutSpellXpCostMultiplier.set(2.0);
			YHModConfig.COMMON.timeoutSpellBombCostMultiplier.set(3.0);
			cast(player, price(player, plans.apply(SpellCardType.TIMEOUT_SPELL, 100), false), 200, 15, 10, "3 BOMB");
			var last = packet(player, price(player, plans.apply(SpellCardType.LAST_SPELL, 100), false));
			check(last.castStg() == null && last.castNonStg() == null && lines(last).get(3).contains("all remaining LIFE and BOMB"),
					"Last Spell has no ordinary charges");
			settlement(player, normal);
			Language.inject(language("zh_cn"));
			check(lines(rounded).get(3).contains("战内扣 1.2 BOMB，战外扣 6 级经验"), "localized rounded cast");
			check(lines(basic).get(2).contains("退 2 级经验") && lines(basic).get(2).contains("50%"), "localized refund");
			check(lines(timed).get(4).contains("本场禁用这张卡，不扣命"), "localized timeout penalty");
			check(lines(last).get(3).contains("仅限战内"), "localized Last Spell");
		} finally {
			CertificationClientHandler.clearPendingQuote();
			unsafe.putObject(unsafe.staticFieldBase(holder), unsafe.staticFieldOffset(holder), oldHolder);
			Language.inject(original);
			YHModConfig.COMMON_SPEC.acceptConfig(null);
		}
		System.out.println("CertificationQuoteTest passed " + checks + " checks");
	}

	private static CertificationQuote price(ServerPlayer player, SpellHealthPlan plan, boolean excess) {
		var budget = SpellDraftBudget.defaultFallback();
		var nodes = SpecialNodeCounter.summarize(plan.definitions().values());
		if (excess) {
			int count = budget.freeNodeCount() + 1;
			nodes = new SpecialNodeCounter.Summary(count, count, 0, 0, 0, 0, 0, Map.of());
		}
		return CertificationService.price(player, plan, budget, nodes, SpellAnalysis.combine(List.of()),
				false, budget.maxSpawnPerTick(), 0L);
	}

	private static Payments cast(Player player, CertificationQuote quote, long units, long bombRaw, int xp, String bombText) {
		var payments = packet(player, quote);
		check(quote.castCostUnits() == units, "certificate units " + units);
		check(payments.castStg().amount() == bombRaw && payments.castNonStg().amount() == xp, "currency rounding " + units);
		String text = lines(payments).get(3);
		check(text.contains("costs " + bombText + " in combat or " + xp + " XP levels"), text);
		player.experienceLevel = 100;
		var cast = SpellItemCost.payCertifiedUnits(player, units, payments.cardType(), SpellCostContext.SPELL_CAST_NON_STG);
		check(cast.success() && cast.receipt().amount() == payments.castNonStg().amount() && player.experienceLevel == 100 - xp,
				"actual XP payment " + units);
		YHStgApi.setBombRaw(player, 20);
		var combat = SpellItemCost.payCertifiedUnits(player, units, payments.cardType(), SpellCostContext.SPELL_CAST_STG);
		check(combat.success() && combat.receipt().amount() == payments.castStg().amount() && YHStgApi.getBombRaw(player) == 20 - bombRaw,
				"actual BOMB payment " + units);
		return payments;
	}

	private static void settlement(Player player, SpellHealthPlan plan) {
		var config = YHModConfig.COMMON;
		config.certificationStartCostUnits.set(0L);
		var free = price(player, plan, false);
		player.experienceLevel = 0;
		var zero = packet(player, free);
		check(zero.start().amount() == 0 && zero.failureRefund() == 0 && lines(zero).getFirst().contains("0 XP levels"),
				"zero fee and refund");
		check(SpellPaymentRouter.payQuoted(player, free.startPayment()).receipt().amount() == 0 && player.experienceLevel == 0,
				"zero receipt");
		config.certificationStartCostUnits.set(2000L);
		config.certificationRefundOnFailure.set(0.29);
		var decimal = packet(player, price(player, plan, false));
		check(decimal.failureRefund() == 29 && lines(decimal).get(2).contains("29 XP levels (29%"),
				"29% of 100 must refund 29 levels");
		config.certificationRefundOnFailure.set(0.5);
		config.certificationStartCostUnits.set(100L);
		config.certificationIssueFeeEnabled.set(true);
		var offer = price(player, plan, true);
		var shown = packet(player, offer);
		check(shown.issue().amount() == 6 && lines(shown).get(1).contains("6 XP levels"), "paid issuance");
		config.certificationStartPaymentProvider.set(SpellPaymentProviders.POINTS.toString());
		config.certificationRefundOnFailure.set(1.0);
		player.experienceLevel = 20;
		var paid = SpellPaymentRouter.payQuoted(player, offer.startPayment()).receipt();
		var issued = SpellPaymentRouter.payQuoted(player, offer.issuePayment()).receipt();
		check(paid.amount() == shown.start().amount() && issued.amount() == shown.issue().amount() && player.experienceLevel == 9,
				"config reload cannot change the currency or amount of a cached payment");
		check(offer.failureRefund(paid.amount()) == shown.failureRefund() && offer.failureRefund(7) == 3,
				"quoted ratio applies to actual receipt after reload");
		var pointOffer = price(player, plan, true);
		var points = packet(player, pointOffer);
		check(points.start().amount() == 10 && points.issue().amount() == 11 && points.failureRefund() == 10
				&& lines(points).getFirst().contains("10 graze points"), "next quote uses points");
		YHStgApi.setPointsRaw(player, 9);
		check(!SpellPaymentRouter.payQuoted(player, pointOffer.startPayment()).success() && YHStgApi.getPointsRaw(player) == 9,
				"insufficient progress must not be debited");
		YHStgApi.setPointsRaw(player, 10);
		var entry = SpellPaymentRouter.payQuoted(player, pointOffer.startPayment());
		check(entry.success() && entry.receipt().amount() == points.start().amount() && YHStgApi.getPointsRaw(player) == 0,
				"ten progress points pay a ten-point entry");
		SpellPaymentRouter.refund(player, entry.receipt());
		check(YHStgApi.getPointsRaw(player) == 10 && YHStgApi.getPoints(player) == 0.1, "point refund and public display scale");
		config.certificationStartPaymentProvider.set(SpellPaymentProviders.BOMB.toString());
		config.certificationRefundOnFailure.set(0.5);
		var bombOffer = price(player, plan, false);
		var bomb = packet(player, bombOffer);
		check(bomb.failureRefund() == 2 && lines(bomb).get(2).contains("0.4 BOMB"), "refund rounds in fifths");
		YHStgApi.setBombRaw(player, 5);
		var receipt = SpellPaymentRouter.payQuoted(player, bombOffer.startPayment()).receipt();
		check(receipt.amount() == bomb.start().amount() && YHStgApi.getBombRaw(player) == 0, "whole BOMB entry");
		SpellPaymentRouter.refund(player, new PaymentReceipt(receipt.receiptId(), receipt.provider(), receipt.context(),
				bombOffer.failureRefund(receipt.amount()), receipt.payload()));
		check(YHStgApi.getBomb(player) == 0.4, "actual fractional BOMB refund");
		config.certificationStartPaymentProvider.set(SpellPaymentProviders.LIFE.toString());
		var life = price(player, plan, false);
		check(lines(packet(player, life)).getFirst().contains("1 LIFE"), "life provider");
		YHStgApi.setLife(player, 2);
		check(SpellPaymentRouter.payQuoted(player, life.startPayment()).success() && YHStgApi.getLife(player) == 1
				&& !SpellPaymentRouter.payQuoted(player, life.startPayment()).success(), "last LIFE cannot be spent");
		config.certificationStartPaymentProvider.set("test:missing");
		check(lines(packet(player, price(player, plan, false))).getFirst().contains("5 XP levels"), "unknown provider fallback");
		var custom = new ExperiencePaymentProvider() {
			int calls;
			@Override public ResourceLocation id() { return ResourceLocation.parse("test:mana"); }
			@Override public PaymentQuote quote(ServerPlayer who, long units, SpellCostContext context) {
				return new PaymentQuote(this, context, units, 6L + ++calls, "Magic");
			}
		};
		SpellPaymentProviders.register(custom);
		config.certificationStartPaymentProvider.set(custom.id().toString());
		var dynamic = price(player, plan, false);
		var preview = packet(player, dynamic);
		check(preview.start().provider().equals("test:mana") && preview.start().amount() == 7
				&& preview.start().description().equals("Magic") && lines(preview).getFirst().contains("7 test:mana (Magic)"),
				"external provider amount, id and description");
		player.experienceLevel = 20;
		check(SpellPaymentRouter.payQuoted(player, dynamic.startPayment()).receipt().amount() == 7
				&& SpellPaymentRouter.payQuoted(player, dynamic.issuePayment()).receipt().amount() == 8 && custom.calls == 2,
				"each fee quoted only once");
	}

	private static Payments packet(ServerPlayer player, CertificationQuote quote) {
		return roundTrip(CertificationQuoteToClient.class, new CertificationQuoteToClient(player, 42L, quote)).payments();
	}

	private static <T> T roundTrip(Class<T> type, T original) {
		var codec = new CodecAdaptor<>(type).toNetwork();
		var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
		try {
			codec.encode(buffer, original);
			var decoded = codec.decode(buffer);
			check(original.equals(decoded) && buffer.readableBytes() == 0, "wire format " + type.getSimpleName());
			return decoded;
		} finally {
			buffer.release();
		}
	}

	private static List<String> lines(Payments payments) {
		return CertificationScreen.paymentLines(payments).stream().map(Component::getString).toList();
	}

	private static Language language(String code) throws IOException {
		var entries = new HashMap<String, String>();
		try (var input = Files.newInputStream(Path.of("src/main/resources/assets/gensokyo_danmaku/lang", code + ".json"))) {
			Language.loadFromJson(input, entries::put);
		}
		return new Language() {
			@Override public String getOrDefault(String key, String fallback) { return entries.getOrDefault(key, fallback); }
			@Override public boolean has(String key) { return entries.containsKey(key); }
			@Override public boolean isDefaultRightToLeft() { return false; }
			@Override public FormattedCharSequence getVisualOrder(FormattedText text) { throw new AssertionError(); }
		};
	}

	private static void check(boolean ok, String detail) {
		if (!ok) throw new AssertionError(detail);
		checks++;
	}
}
