package vibe.liteming.gensokyodanmaku.content.item.danmaku;

import dev.xkmc.danmakuapi.content.spell.item.ItemSpell;
import dev.xkmc.l2library.content.raytrace.IGlowingTarget;
import dev.xkmc.l2library.content.raytrace.RayTraceUtil;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.util.FakePlayer;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellPermissionService;
import vibe.liteming.gensokyodanmaku.content.spell.item.SpellContainer;
import vibe.liteming.gensokyodanmaku.init.data.YHLangData;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;

/** The nine native YH player cards retain their original item interaction and cost flow. */
public class SpellItem extends ProjectileWeaponItem implements IGlowingTarget, ISpellItem {

	private final Supplier<? extends ItemSpell> spell;
	private final boolean requireTarget;
	private final Supplier<Item> projectile;

	public SpellItem(Properties properties, Supplier<? extends ItemSpell> spell,
			boolean requireTarget, Supplier<Item> projectile) {
		super(properties.stacksTo(1));
		this.spell = spell;
		this.requireTarget = requireTarget;
		this.projectile = projectile;
	}

	@Override
	public String getDescriptionId() {
		// The original card names already exist in the retained bilingual language sources.
		return super.getDescriptionId().replace("item.gensokyo_danmaku.", "item.youkaishomecoming.");
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isShiftKeyDown() && GrazeHelper.isPlayerSpellBeingCast(player)) {
			if (!level.isClientSide() && player instanceof ServerPlayer sp) GrazeHelper.tryForceCloseSpell(sp, stack);
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
		}
		if (GrazeHelper.forbidSpellCardWithMessage(player)) return InteractionResultHolder.fail(stack);
		if (player.isShiftKeyDown() && GrazeHelper.isManualCombatMode()) {
			if (!level.isClientSide()) GrazeHelper.tryToggleManualCombat(player);
			return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
		}
		boolean consume = !player.getAbilities().instabuild && !(player instanceof FakePlayer);
		return castSpell(stack, player, consume, true)
				? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
	}

	@Override
	public boolean castSpell(ItemStack stack, Player player, boolean consume, boolean cooldown) {
		if (!SpellPermissionService.canCastWithMessage(player)
				|| GrazeHelper.forbidSpellCardWithMessage(player)
				|| GrazeHelper.forbidItemDanmaku(player)) return false;
		var target = GrazeHelper.resolveSpellTarget(player);
		if (player instanceof ServerPlayer sp) {
			if (consume && !SpellItemCost.tryPay(sp, 0)) return false;
			SpellContainer.castSpell(sp, spell, target, GrazeHelper.spellCardKey(stack));
			GrazeHelper.onPlayerSpellCast(sp);
			if (cooldown) sp.getCooldowns().addCooldown(this, YHModConfig.COMMON.playerSpellCooldown.get());
			if (DynamicSpellItem.getTag(stack).getBoolean("single_use")) stack.shrink(1);
		}
		return true;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> list, TooltipFlag flag) {
		if (GrazeHelper.isManualCombatMode()) list.add(YHLangData.STG_TOGGLE_TIP.get());
		SpellItemCost.appendCostTooltip(list, 0);
		if (DynamicSpellItem.getTag(stack).getBoolean("single_use")) list.add(YHLangData.SPELL_SINGLE_USE.get());
		if (requireTarget) list.add(YHLangData.SPELL_TARGET.get());
	}

	@Override
	public void inventoryTick(ItemStack stack, Level level, Entity user, int slot, boolean selected) {
		if (user instanceof Player player && level.isClientSide() && selected)
			RayTraceUtil.clientUpdateTarget(player, GrazeHelper.SPELL_TARGET_RANGE);
	}

	@Override public Predicate<ItemStack> getAllSupportedProjectiles() { return stack -> stack.is(projectile.get()); }
	@Override public int getDefaultProjectileRange() { return 40; }
	@Override public int getDistance(ItemStack stack) { return (int) GrazeHelper.SPELL_TARGET_RANGE; }

	@Override
	protected void shootProjectile(LivingEntity shooter, Projectile projectile, int index,
			float velocity, float inaccuracy, float angle, LivingEntity target) {
		// SpellContainer and CardHolder emit the spell, as in the API's 1.21 SpellItem.
	}
}
