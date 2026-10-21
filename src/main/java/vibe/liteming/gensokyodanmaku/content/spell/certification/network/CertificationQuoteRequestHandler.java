package vibe.liteming.gensokyodanmaku.content.spell.certification.network;

import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationManager;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationQuote;
import vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationService;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisException;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.CertificationActionPlacement;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import net.minecraft.world.item.ItemStack;

/**
 * Server-side quote handling: analyze (certification profile), hash, cost and
 * cache the quote + definition keyed by quoteId. The player must hold an
 * unfinished card bound to the definition, but authorship is irrelevant; the
 * analyzer and health-plan validator decide whether it is certifiable.
 */
public final class CertificationQuoteRequestHandler {

	private CertificationQuoteRequestHandler() {
	}

	public static void accept(ServerPlayer player, String spellId) {
		try {
			if (spellId == null || spellId.isEmpty()) {
				player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(YHLangData.CERT_QUOTE_MISSING_SPELL_ID.get()), false);
				return;
			}
			ResourceLocation loc = ResourceLocation.tryParse(spellId);
			SpellDefinition def = loc == null ? null : SpellRegistry.get(loc);
			if (def == null) {
				player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(YHLangData.CERT_QUOTE_UNKNOWN_DEFINITION.get()), false);
				return;
			}
			accept(player, def);
		} catch (Exception e) {
			GensokyoDanmaku.LOGGER.error("Failed to quote spell {}", spellId, e);
			player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(YHLangData.CERT_QUOTE_INTERNAL_ERROR.get()), false);
		}
	}

	public static void accept(ServerPlayer player, SpellDefinition definition) {
		if (!vibe.liteming.gensokyodanmaku.init.data.YHModConfig.COMMON.certificationEnabled.get()) {
			player.displayClientMessage(YHLangData.CERT_DISABLED.get(), false);
			return;
		}
		ItemStack draft = CertificationService.findUnfinishedDraft(player, definition.id);
		if (draft.isEmpty()) {
			player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(
					YHLangData.CERT_QUOTE_MISSING_DRAFT.get()), false);
			return;
		}
		CertificationQuote quote;
		try {
			definition = vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem
					.applyDraftTraits(draft, definition);
			vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry.register(definition);
			if (!vibe.liteming.gensokyodanmaku.content.spell.runtime.CustomSpellStorage
					.saveSpell(player.server, definition)) {
				throw new IllegalStateException("Failed to persist draft card traits");
			}
			quote = CertificationService.quote(player, definition);
		} catch (CertificationActionPlacement.PlacementException e) {
			GensokyoDanmaku.LOGGER.info("Certification quote rejected by action placement for {}: {}",
					definition.id, e.getMessage());
			player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(
					YHLangData.CERT_QUOTE_INVALID_INITIALIZATION.get()), false);
			return;
		} catch (SpellAnalysisException e) {
			GensokyoDanmaku.LOGGER.info("Certification quote rejected by spell analysis for {}: {}",
					definition.id, e.getMessage());
			player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(
					YHLangData.CERT_QUOTE_ANALYSIS_REJECTED.get()), false);
			return;
		} catch (IllegalArgumentException e) {
			GensokyoDanmaku.LOGGER.info("Certification quote rejected by spell-health plan for {}: {}",
					definition.id, e.getMessage());
			player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(
					YHLangData.CERT_QUOTE_INVALID_HEALTH_PLAN.get()), false);
			return;
		} catch (RuntimeException e) {
			GensokyoDanmaku.LOGGER.error("Certification quote failed for {}", definition.id, e);
			player.displayClientMessage(YHLangData.CERT_QUOTE_FAIL.get(
					YHLangData.CERT_QUOTE_INTERNAL_ERROR.get()), false);
			return;
		}
		CertificationManager.INSTANCE.setQuote(player, quote, definition);
		GensokyoDanmaku.HANDLER.toClientPlayer(
				new CertificationQuoteToClient(quote), player);
	}
}
