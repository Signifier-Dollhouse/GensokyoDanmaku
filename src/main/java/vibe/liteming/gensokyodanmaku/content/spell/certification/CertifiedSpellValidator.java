package vibe.liteming.gensokyodanmaku.content.spell.certification;

import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellHealthPlan;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellDefinition;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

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
		return getCertifiedDuration(stack);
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
		ResourceLocation id = DynamicSpellItem.getSpellId(stack);
		return id != null ? SpellRegistry.get(id) : null;
	}

	@Nullable
	public static SpellHealthPlan resolveCertifiedPlan(ServerPlayer player, ItemStack stack) {
		SpellDefinition def = resolveCertifiedDefinition(player, stack);
		return def != null ? SpellHealthPlan.analyze(def, SpellRegistry::get) : null;
	}
}
