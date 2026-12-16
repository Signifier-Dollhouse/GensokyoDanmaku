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

	public static void accept(ServerPlayer player, String spellId, long requestId) {
		CertificationManager.INSTANCE.clearQuote(player.getUUID());
		try {
			if (spellId == null || spellId.isEmpty()) {
				reject(player, "", requestId, YHLangData.CERT_QUOTE_MISSING_SPELL_ID);
				return;
			}
			ResourceLocation loc = ResourceLocation.tryParse(spellId);
			SpellDefinition def = loc == null ? null : SpellRegistry.get(loc);
			if (def == null) {
				reject(player, spellId, requestId, YHLangData.CERT_QUOTE_UNKNOWN_DEFINITION);
				return;
			}
			accept(player, def, requestId);
		} catch (Exception e) {
			GensokyoDanmaku.LOGGER.error("Failed to quote spell {}", spellId, e);
			reject(player, spellId, requestId, YHLangData.CERT_QUOTE_INTERNAL_ERROR);
		}
	}

	private static void reject(ServerPlayer player, String spellId, long requestId, YHLangData reason) {
		GensokyoDanmaku.HANDLER.toClientPlayer(new CertificationQuoteErrorToClient(spellId, requestId, reason.key()), player);
	}

	private static void accept(ServerPlayer player, SpellDefinition definition, long requestId) {
		String spellId = definition.id.toString();
		if (!vibe.liteming.gensokyodanmaku.init.data.YHModConfig.COMMON.certificationEnabled.get()) {
			reject(player, spellId, requestId, YHLangData.CERT_DISABLED);
			return;
		}
		ItemStack draft = CertificationService.findUnfinishedDraft(player, definition.id);
		if (draft.isEmpty()) {
			reject(player, spellId, requestId, YHLangData.CERT_QUOTE_MISSING_DRAFT);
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
			reject(player, spellId, requestId, YHLangData.CERT_QUOTE_INVALID_INITIALIZATION);
			return;
		} catch (SpellAnalysisException e) {
			GensokyoDanmaku.LOGGER.info("Certification quote rejected by spell analysis for {}: {}",
					definition.id, e.getMessage());
			reject(player, spellId, requestId, YHLangData.CERT_QUOTE_ANALYSIS_REJECTED);
			return;
		} catch (IllegalArgumentException e) {
			GensokyoDanmaku.LOGGER.info("Certification quote rejected by spell-health plan for {}: {}",
					definition.id, e.getMessage());
			reject(player, spellId, requestId, YHLangData.CERT_QUOTE_INVALID_HEALTH_PLAN);
			return;
		} catch (RuntimeException e) {
			GensokyoDanmaku.LOGGER.error("Certification quote failed for {}", definition.id, e);
			reject(player, spellId, requestId, YHLangData.CERT_QUOTE_INTERNAL_ERROR);
			return;
		}
		var packet = new CertificationQuoteToClient(player, requestId, quote);
		CertificationManager.INSTANCE.setQuote(player, quote, definition);
		GensokyoDanmaku.HANDLER.toClientPlayer(packet, player);
	}
}
