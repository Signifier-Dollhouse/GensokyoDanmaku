package vibe.liteming.gensokyodanmaku.content.spell.spellcard;

import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.api.DanmakuLaser;
import dev.xkmc.danmakuapi.api.IDanmakuEntity;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.danmakuapi.content.entity.ItemLaserEntity;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import dev.xkmc.danmakuapi.init.data.DanmakuDamageTypes;
import dev.xkmc.danmakuapi.init.registrate.DanmakuEntities;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public interface LivingCardHolder extends CardHolder {

	LivingEntity self();

	LivingEntity shooter();

	/** Player STG power inherited from the original CardHolder contract. */
	default double casterPower() {
		return 0;
	}

	@Override
	default Vec3 center() {
		return self().position().add(0, self().getBbHeight() / 2, 0);
	}

	@Override
	default Vec3 forward() {
		var target = target();
		if (target != null) {
			Vec3 delta = target.subtract(center());
			if (delta.lengthSqr() >= 1e-6) return delta.normalize();
		}
		return self().getForward();
	}

	@Override
	default @Nullable Vec3 target() {
		var le = targetEntity();
		if (le == null) return null;
		return le.position().add(0, le.getBbHeight() / 2, 0);
	}

	@Override
	default @Nullable Vec3 targetVelocity() {
		var le = targetEntity();
		if (le == null) return null;
		return le.getDeltaMovement();
	}

	@Override
	default RandomSource random() {
		return self().getRandom();
	}

	@Nullable
	LivingEntity targetEntity();

	@Override
	default ItemBulletEntity prepareDanmaku(int life, Vec3 vec, DanmakuBullet type, DyeColor color) {
		var danmaku = new vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity(
				vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities.RUNTIME_DANMAKU.get(), shooter(), self().level());
		danmaku.setPos(center());
		danmaku.captureHarmfulPlayerSnapshot(shooter(), targetEntity());
		if (shooter() instanceof net.minecraft.world.entity.player.Player)
			danmaku.restrictPlayerSpellDamage(targetEntity());
		danmaku.setItem(type.get(color).asStack());
		// Runtime callbacks need both collision probes.  The runtime entity applies
		// the legacy pass-through default when no block hook is configured.
		danmaku.setup(getDamage(type), life, true, true, vec);
		danmaku.setRetargetTarget(targetEntity());
		return danmaku;
	}

	@Override
	default ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 vec, float len, DanmakuLaser type, DyeColor color) {
		vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity danmaku = new vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity(
				vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities.RUNTIME_LASER.get(), shooter(), self().level());
		danmaku.captureHarmfulPlayerSnapshot(shooter(), targetEntity());
		if (shooter() instanceof net.minecraft.world.entity.player.Player)
			danmaku.restrictPlayerSpellDamage(targetEntity());
		danmaku.setItem(type.get(color).asStack());
		danmaku.setup(getDamage(type), life, len, true, vec);
		// Laser geometry/rendering starts half an entity-height above its position.
		danmaku.setPos(pos.subtract(0, danmaku.getBbHeight() / 2.0, 0));
		danmaku.setupLength = type.setupLength();
		return danmaku;
	}

	@Override
	default void shoot(SimplifiedProjectile danmaku) {
		self().level().addFreshEntity(danmaku);
	}

	default vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity prepareTextDanmaku(
			int life, Vec3 pos, Vec3 dir, float size, String text, int textColor) {
		var danmaku = new vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity(
				vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities.TEXT_DANMAKU.get(), shooter(), self().level());
		danmaku.configureText(text, size, textColor);
		danmaku.captureHarmfulPlayerSnapshot(shooter(), targetEntity());
		if (shooter() instanceof net.minecraft.world.entity.player.Player)
			danmaku.restrictPlayerSpellDamage(targetEntity());
		var type = dev.xkmc.danmakuapi.init.registrate.DanmakuItems.Laser.PENCIL;
		danmaku.setup(getDamage(type), life, danmaku.length, true, dir);
		danmaku.setPos(pos.subtract(0, danmaku.getBbHeight() / 2.0, 0));
		danmaku.setupLength = type.setupLength();
		return danmaku;
	}

	@Override
	default DamageSource getDanmakuDamageSource(IDanmakuEntity danmaku) {
		return DanmakuDamageTypes.danmaku(danmaku);
	}

	default float getDamage(DanmakuBullet type) { return getDamage(); }
	default float getDamage(DanmakuLaser type) { return getDamage(); }

	default float getDamage() {
		return 4.0f;
	}

	default vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity prepareShooter(
			vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterData data,
			dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard spell) {
		vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity shooter =
				new vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity(
						vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities.SHOOTER.get(), self().level());
		shooter.setup(shooter(), targetEntity(), data, spell);
		return shooter;
	}

	default void shoot(vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity shooter) {
		if (self() != null) {
			self().level().addFreshEntity(shooter);
		}
	}
}
