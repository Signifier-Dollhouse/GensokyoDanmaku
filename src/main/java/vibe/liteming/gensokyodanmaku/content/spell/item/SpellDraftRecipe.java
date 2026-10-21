package vibe.liteming.gensokyodanmaku.content.spell.item;

import vibe.liteming.gensokyodanmaku.content.item.danmaku.DynamicSpellItem;
import vibe.liteming.gensokyodanmaku.content.item.danmaku.SpellAuraItem;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellCardType;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellRegistry;
import vibe.liteming.gensokyodanmaku.init.GensokyoDanmaku;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import org.jetbrains.annotations.Nullable;


/** Shapeless draft-card recipe whose output budget is resolved at craft time. */
public class SpellDraftRecipe extends ShapelessRecipe {

	public static final ResourceLocation SERIALIZER_ID =
			GensokyoDanmaku.loc("spell_draft");
	@Nullable
	private final ResourceLocation bossSpell;

	private final ShapelessRecipe base;

	public SpellDraftRecipe(ShapelessRecipe base, java.util.Optional<ResourceLocation> bossSpell) {
		super(base.getGroup(), base.category(), base.getResultItem(RegistryAccess.EMPTY).copy(), base.getIngredients());
		this.base = base;
		this.bossSpell = bossSpell.orElse(null);
	}

	/** GD represents migrated preset items as complete dynamic cards. */
	private static boolean isPreset(ItemStack stack) {
		ResourceLocation id = DynamicSpellItem.getSpellId(stack);
		return stack.getItem() instanceof DynamicSpellItem && DynamicSpellItem.isComplete(stack)
				&& !vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator.isCertified(stack)
				&& id != null && SpellRegistry.hasDefault(id);
	}

	@Override
	public ItemStack assemble(CraftingInput container, HolderLookup.Provider access) {
		ItemStack stack = super.assemble(container, access);
		int baseTier = 1;
		int addedBossSpells = 0;
		ItemStack existingCard = ItemStack.EMPTY;
		SpellCardType auraType = null;
		boolean exAura = false;
		boolean waterWash = false;
		long cardCount = container.items().stream().filter(v -> v.getItem() instanceof DynamicSpellItem).count();
		for (int i = 0; i < container.size(); i++) {
			ItemStack item = container.getItem(i);
			waterWash |= item.is(Items.WATER_BUCKET);
			if (isPreset(item) && cardCount > 1) {
				addedBossSpells++;
			} else if (item.getItem() instanceof DynamicSpellItem) {
				baseTier = Math.max(baseTier, DynamicSpellItem.getRank(item).tierNumber());
				existingCard = item;
			} else if (item.getItem() instanceof SpellAuraItem aura) {
				if (!aura.isEx()) auraType = aura.type();
				exAura |= aura.isEx();
			}
		}
		if (bossSpell != null) {
			addedBossSpells = Math.max(1, addedBossSpells);
		}
		int targetTier = baseTier + (addedBossSpells > 0 ? addedBossSpells : 0);
		boolean auraConversion = !existingCard.isEmpty() && (auraType != null || exAura)
				&& addedBossSpells == 0 && bossSpell == null;
		vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCardRank rank =
				vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCardRank.fromTier(targetTier);
		
		// Aura conversion is only legal before certification. Preserve the bound
		// draft and its budget instead of laundering a completed certificate.
		if (!existingCard.isEmpty() && existingCard.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA)) {
			stack.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
					net.minecraft.world.item.component.CustomData.of(DynamicSpellItem.getTag(existingCard)));
			if (!auraConversion) {
				// Preserve the historical wash/upgrade behavior. Only aura conversion
				// refuses completed or certified cards.
				DynamicSpellItem.setComplete(stack, false);
				DynamicSpellItem.updateTag(stack, tag -> tag.remove(vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator.TAG_CERTIFIED_HASH));
				DynamicSpellItem.updateTag(stack, tag -> tag.remove(vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator.TAG_CERTIFICATE_ID));
				DynamicSpellItem.updateTag(stack, tag -> tag.remove(vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator.TAG_CERTIFIED_DURATION));
				DynamicSpellItem.updateTag(stack, tag -> tag.remove(vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator.TAG_CERTIFIED_COST));
			}
		}
		DynamicSpellItem.setRank(stack, rank);
		if (!auraConversion) {
			DynamicSpellItem.setDraftBudget(stack, rank.createBudget());
			DynamicSpellItem.clearMissingDraftBinding(stack);
		}
		if (waterWash && !existingCard.isEmpty()) DynamicSpellItem.setCardFaceRefreshRequired(stack, true);
		if (auraType != null) DynamicSpellItem.setCardType(stack, auraType);
		if (exAura) DynamicSpellItem.setExSpell(stack, true);
		if (DynamicSpellItem.getCardType(stack) == SpellCardType.NON_SPELL
				&& DynamicSpellItem.isExSpell(stack)) return ItemStack.EMPTY;
		return stack;
	}

	@Override
	public boolean matches(CraftingInput container, net.minecraft.world.level.Level level) {
		if (!super.matches(container, level)) return false;
        long cards = container.items().stream().filter(v -> v.getItem() instanceof DynamicSpellItem).count();
        if (cards > 1 && (container.items().stream().filter(SpellDraftRecipe::isPreset).count() != cards - 1
                || container.items().stream().allMatch(v -> v.isEmpty() || isPreset(v)))) return false;
		ItemStack card = ItemStack.EMPTY;
		boolean ex = false;
		SpellCardType type = null;
		for (int i = 0; i < container.size(); i++) {
			ItemStack stack = container.getItem(i);
			if (stack.getItem() instanceof DynamicSpellItem) card = stack;
			if (stack.getItem() instanceof SpellAuraItem aura) {
				ex |= aura.isEx();
				if (!aura.isEx()) type = aura.type();
			}
		}
		if (card.isEmpty()) return true;
		boolean auraConversion = type != null || ex;
		if (auraConversion && (DynamicSpellItem.isComplete(card)
				|| vibe.liteming.gensokyodanmaku.content.spell.certification.CertifiedSpellValidator
				.isCertified(card))) return false;
		SpellCardType resultType = type == null ? DynamicSpellItem.getCardType(card) : type;
		return !(resultType == SpellCardType.NON_SPELL && (ex || DynamicSpellItem.isExSpell(card)));
	}

	@Override
	public ItemStack getResultItem(HolderLookup.Provider access) {
		ItemStack stack = super.getResultItem(access).copy();
		int tier = bossSpell != null ? 2 : 1;
		vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCardRank rank =
				vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellCardRank.fromTier(tier);
		DynamicSpellItem.setRank(stack, rank);
		DynamicSpellItem.setDraftBudget(stack, rank.createBudget());
		return stack;
	}


	@Override
	public RecipeSerializer<?> getSerializer() {
		return Serializer.INSTANCE;
	}

	public static final class Serializer implements RecipeSerializer<SpellDraftRecipe> {
		public static final Serializer INSTANCE = new Serializer();
		private static final com.mojang.serialization.MapCodec<SpellDraftRecipe> CODEC =
				com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(i -> i.group(
						RecipeSerializer.SHAPELESS_RECIPE.codec().forGetter((SpellDraftRecipe r) -> r.base),
						ResourceLocation.CODEC.optionalFieldOf("boss_spell").forGetter(r -> java.util.Optional.ofNullable(r.bossSpell))
				).apply(i, SpellDraftRecipe::new));
		private static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SpellDraftRecipe> STREAM_CODEC =
				new net.minecraft.network.codec.StreamCodec<>() {
					@Override public SpellDraftRecipe decode(net.minecraft.network.RegistryFriendlyByteBuf buf) {
						var base = RecipeSerializer.SHAPELESS_RECIPE.streamCodec().decode(buf);
						return new SpellDraftRecipe(base, buf.readBoolean() ? java.util.Optional.of(buf.readResourceLocation()) : java.util.Optional.empty());
					}
					@Override public void encode(net.minecraft.network.RegistryFriendlyByteBuf buf, SpellDraftRecipe recipe) {
						RecipeSerializer.SHAPELESS_RECIPE.streamCodec().encode(buf, recipe.base);
						buf.writeBoolean(recipe.bossSpell != null);
						if (recipe.bossSpell != null) buf.writeResourceLocation(recipe.bossSpell);
					}
				};
		@Override public com.mojang.serialization.MapCodec<SpellDraftRecipe> codec() { return CODEC; }
		@Override public net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf, SpellDraftRecipe> streamCodec() { return STREAM_CODEC; }
	}
}
