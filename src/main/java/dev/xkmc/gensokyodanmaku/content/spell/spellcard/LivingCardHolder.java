package dev.xkmc.gensokyodanmaku.content.spell.spellcard;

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
		ItemBulletEntity danmaku = new ItemBulletEntity(DanmakuEntities.ITEM_DANMAKU.get(), shooter(), self().level());
		danmaku.setPos(center());
		danmaku.setItem(type.get(color).asStack());
		danmaku.setup(getDamage(), life, true, true, vec);
		return danmaku;
	}

	@Override
	default ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 vec, float len, DanmakuLaser type, DyeColor color) {
		ItemLaserEntity danmaku = new ItemLaserEntity(DanmakuEntities.ITEM_LASER.get(), shooter(), self().level());
		danmaku.setItem(type.get(color).asStack());
		danmaku.setup(getDamage(), life, len, true, vec);
		danmaku.setPos(pos);
		return danmaku;
	}

	@Override
	default void shoot(SimplifiedProjectile danmaku) {
		self().level().addFreshEntity(danmaku);
	}

	@Override
	default DamageSource getDanmakuDamageSource(IDanmakuEntity danmaku) {
		return DanmakuDamageTypes.danmaku(danmaku);
	}

	default float getDamage() {
		return 4.0f;
	}

	default dev.xkmc.gensokyodanmaku.content.spell.shooter.ShooterEntity prepareShooter(
			dev.xkmc.gensokyodanmaku.content.spell.shooter.ShooterData data,
			dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard spell) {
		dev.xkmc.gensokyodanmaku.content.spell.shooter.ShooterEntity shooter =
				new dev.xkmc.gensokyodanmaku.content.spell.shooter.ShooterEntity(
						dev.xkmc.gensokyodanmaku.init.registrate.GDMEntities.SHOOTER.get(), self().level());
		shooter.setup(shooter(), targetEntity(), data, spell);
		return shooter;
	}

	default void shoot(dev.xkmc.gensokyodanmaku.content.spell.shooter.ShooterEntity shooter) {
		if (self() != null) {
			self().level().addFreshEntity(shooter);
		}
	}
}
