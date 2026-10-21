package vibe.liteming.gensokyodanmaku.content.spell.certification;

import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisLimits;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisProfile;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalyzer;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapabilityPolicies;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapabilityPolicy;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHash;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;

public final class CertifiedSpellValidator {

	public static final String TAG_CERTIFICATE_ID = "certificate_id";
	public static final String TAG_CERTIFIED_HASH = "certified_hash";
	public static final String TAG_CERTIFIED_DURATION = "certified_duration";
	public static final String TAG_CERTIFIED_COST = "certified_cost";

	private CertifiedSpellValidator() {}

	public static boolean isCertified(ItemStack stack) {
		if (stack == null || stack.isEmpty()) return false;
		CompoundTag tag = DynamicSpellItem.getTag(stack);
		return tag != null && tag.contains(TAG_CERTIFIED_HASH);
	}

	@Nullable
	public static String getCertifiedHash(ItemStack stack) {
		CompoundTag tag = DynamicSpellItem.getTag(stack);
		return tag != null && tag.contains(TAG_CERTIFIED_HASH) ? tag.getString(TAG_CERTIFIED_HASH) : null;
	}

	@Nullable
	public static String getCertificateId(ItemStack stack) {
		CompoundTag tag = DynamicSpellItem.getTag(stack);
		if (tag == null || !tag.contains(TAG_CERTIFICATE_ID)) return null;
		String id = tag.getString(TAG_CERTIFICATE_ID);
		return id.isBlank() ? null : id;
	}

	public static int getCertifiedDuration(ItemStack stack) {
		CompoundTag tag = DynamicSpellItem.getTag(stack);
		return tag != null && tag.contains(TAG_CERTIFIED_DURATION) ? tag.getInt(TAG_CERTIFIED_DURATION) : 0;
	}

	public static long getCertifiedCost(ItemStack stack) {
		CompoundTag tag = DynamicSpellItem.getTag(stack);
		return tag != null && tag.contains(TAG_CERTIFIED_COST) ? tag.getLong(TAG_CERTIFIED_COST) : 0;
	}

	public static int getCertifiedCastDuration(ItemStack stack) {
		return CertificationService.rewardDurationTicks(getCertifiedDuration(stack));
	}

	public static void tagCertified(ItemStack stack, SpellCertificate certificate) {
		tagCertified(stack, certificate.certificateId().toString(), certificate.definitionHash(), certificate.certifiedDuration(), certificate.costUnits());
	}

	public static void tagCertified(ItemStack stack, String certificateId, String hash, int duration, long cost) {
		DynamicSpellItem.updateTag(stack, tag -> {
			tag.putString(TAG_CERTIFICATE_ID, certificateId);
			tag.putString(TAG_CERTIFIED_HASH, hash);
			tag.putInt(TAG_CERTIFIED_DURATION, duration);
			tag.putLong(TAG_CERTIFIED_COST, cost);
		});
	}

	@Nullable
	public static SpellDefinition resolveCertifiedDefinition(ServerPlayer player, ItemStack stack) {
		SpellHealthPlan plan = resolveCertifiedPlan(player, stack);
		return plan == null ? resolveLegacyDefinition(player, stack) : plan.rootDefinition();
	}

	@Nullable
	public static SpellHealthPlan resolveCertifiedPlan(ServerPlayer player, ItemStack stack) {
		String hash = getCertifiedHash(stack);
		if (hash == null || !hash.matches("[0-9a-f]{64}")) return null;
		SpellCertificate certificate = CertifiedSpellStorage.loadCertificate(player.server, hash);
		if (certificate == null) return null;
		if (certificate.healthPlanVersion() < SpellCertificate.CURRENT_HEALTH_PLAN_VERSION) return null;
		if (certificate.certificateId() == null
				|| !hash.equals(certificate.definitionHash())
				|| certificate.certifiedDuration() < 0
				|| certificate.certifiedDuration() > 1200
				|| !certificate.certificateId().toString().equals(getCertificateId(stack))
				|| getCertifiedDuration(stack) != certificate.certifiedDuration()
				|| getCertifiedCost(stack) != certificate.costUnits()
				|| certificate.costUnits() < 0) {
			return null;
		}
		SpellHealthPlan plan = certificate.healthPlanVersion() >= SpellCertificate.CURRENT_HEALTH_PLAN_VERSION
				? CertifiedSpellStorage.loadHealthPlan(player.server, hash) : null;
		if (plan == null) return null;
		SpellDefinition def = plan == null ? CertifiedSpellStorage.loadDefinition(player.server, hash) : plan.rootDefinition();
		if (def == null) return null;
		String actual = plan == null ? SpellHash.canonicalHash(def)
				: SpellHash.canonicalBundleHash(plan.definitions());
		if (!actual.equals(hash)) return null;
		if (plan != null && (plan.totalDurationTicks() != certificate.certifiedDuration()
				|| plan.totalHealth() <= 0)) return null;
		SpellAnalysisLimits configuredLimits = SpellAnalysisLimits.certification();
		SpellAnalysisLimits projectionLimits = plan != null && plan.totalDurationTicks() > 0
				? configuredLimits.withCertificationWindow(Math.min(configuredLimits.certificationWindowTicks(),
						plan.totalDurationTicks()))
				: configuredLimits;
		try {
			boolean operatorTest = certificate.operatorTest() || hasLegacyOperatorCapability(certificate);
			if (operatorTest) {
				// Derive required capabilities from the immutable definition rather than
				// trusting certificate metadata. Possession never grants OP permission.
				var capabilities = java.util.EnumSet.noneOf(vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCapability.class);
				for (SpellDefinition candidate : plan == null ? java.util.List.of(def) : plan.definitions().values()) {
					capabilities.addAll(SpellAnalyzer.analyzeOperatorTest(candidate,
							projectionLimits).requiredCapabilities());
				}
				boolean requiresOperator = capabilities.stream()
						.anyMatch(cap -> SpellCapabilityPolicies.currentPolicy(cap) == SpellCapabilityPolicy.OP_ONLY);
				if (requiresOperator && !player.hasPermissions(2)) return null;
			} else if (certificate.draftBudget() != null) {
				CertificationService.validateCertifiedPlan(plan, certificate.draftBudget());
			} else {
				if (certificate.certificationRulesVersion() >= SpellCertificate.CURRENT_RULES_VERSION) return null;
				try {
					for (SpellDefinition candidate : plan == null ? java.util.List.of(def) : plan.definitions().values()) {
						SpellAnalyzer.analyze(candidate, SpellAnalysisProfile.CERTIFICATION, projectionLimits);
					}
				} catch (IllegalArgumentException e) {
					int count = (plan == null ? java.util.List.of(def) : plan.definitions().values()).stream()
							.mapToInt(SpecialNodeCounter::count).sum();
					if (count <= 0 || count > certificate.specialNodeQuota()) return null;
					for (SpellDefinition candidate : plan == null ? java.util.List.of(def) : plan.definitions().values()) {
						SpellAnalyzer.analyze(candidate, SpellAnalysisProfile.CERTIFICATION,
								projectionLimits, SpellCapabilityPolicies.experimentalCapabilities());
					}
				}
			}
		} catch (IllegalArgumentException e) {
			// capability policy or hard limits now reject this definition
			return null;
		}
		return plan;
	}

	@Nullable
	private static SpellDefinition resolveLegacyDefinition(ServerPlayer player, ItemStack stack) {
		String hash = getCertifiedHash(stack);
		if (hash == null || !hash.matches("[0-9a-f]{64}")) return null;
		SpellCertificate certificate = CertifiedSpellStorage.loadCertificate(player.server, hash);
		if (certificate == null || certificate.healthPlanVersion() >= SpellCertificate.CURRENT_HEALTH_PLAN_VERSION) {
			return null;
		}
		if (certificate.certificateId() == null
				|| !hash.equals(certificate.definitionHash())
				|| certificate.certifiedDuration() < 0
				|| certificate.certifiedDuration() > 1200
				|| !certificate.certificateId().toString().equals(getCertificateId(stack))
				|| getCertifiedDuration(stack) != certificate.certifiedDuration()
				|| getCertifiedCost(stack) != certificate.costUnits()
				|| certificate.costUnits() < 0) return null;
		SpellDefinition definition = CertifiedSpellStorage.loadDefinition(player.server, hash);
		if (definition == null || !hash.equals(SpellHash.canonicalHash(definition))) return null;
		SpellAnalysisLimits projectionLimits = SpellAnalysisLimits.certification();
		try {
			boolean operatorTest = certificate.operatorTest() || hasLegacyOperatorCapability(certificate);
			if (operatorTest) {
				var analysis = SpellAnalyzer.analyzeOperatorTest(definition, SpellAnalysisLimits.certification());
				boolean requiresOperator = analysis.requiredCapabilities().stream()
						.anyMatch(cap -> SpellCapabilityPolicies.currentPolicy(cap) == SpellCapabilityPolicy.OP_ONLY);
				if (requiresOperator && !player.hasPermissions(2)) return null;
			} else if (certificate.draftBudget() != null) {
				SpellHealthPlan synthetic = SpellHealthPlan.analyze(definition, id -> null);
				CertificationService.validateCertifiedPlan(synthetic, certificate.draftBudget());
			} else {
				if (certificate.certificationRulesVersion() >= SpellCertificate.CURRENT_RULES_VERSION) return null;
				try {
					SpellAnalyzer.analyze(definition, SpellAnalysisProfile.CERTIFICATION, projectionLimits);
				} catch (IllegalArgumentException e) {
					int count = SpecialNodeCounter.count(definition);
					if (count <= 0 || count > certificate.specialNodeQuota()) return null;
					SpellAnalyzer.analyze(definition, SpellAnalysisProfile.CERTIFICATION,
									projectionLimits, SpellCapabilityPolicies.experimentalCapabilities());
				}
			}
		} catch (IllegalArgumentException e) {
			return null;
		}
		return definition;
	}

	private static boolean hasLegacyOperatorCapability(SpellCertificate certificate) {
		return !certificate.operatorTest() && hasOperatorOnlyCapability(certificate);
	}

	private static boolean hasOperatorOnlyCapability(SpellCertificate certificate) {
		if (certificate.capabilities() == null) return false;
		return certificate.capabilities().stream()
				.anyMatch(cap -> SpellCapabilityPolicies.currentPolicy(cap) == SpellCapabilityPolicy.OP_ONLY);
	}
}
