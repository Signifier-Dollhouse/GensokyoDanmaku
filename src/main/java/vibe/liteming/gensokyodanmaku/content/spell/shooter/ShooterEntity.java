package vibe.liteming.gensokyodanmaku.content.spell.shooter;
import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;
import net.minecraft.network.RegistryFriendlyByteBuf;
import dev.xkmc.danmakuapi.api.DanmakuLaser;

import dev.xkmc.fastprojectileapi.entity.ProjectileMovement;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.fastprojectileapi.spellcircle.SpellCircleHolder;
import dev.xkmc.danmakuapi.content.virtual.DanmakuManager;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import dev.xkmc.l2serial.serialization.marker.SerialField;
import dev.xkmc.l2serial.serialization.codec.PacketCodec;
import dev.xkmc.l2serial.serialization.codec.TagCodec;
import dev.xkmc.l2serial.util.Wrappers;
import vibe.liteming.gensokyodanmaku.content.capability.GrazeHelper;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuDeathMode;
import vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuDeathModeHolder;
import dev.xkmc.danmakuapi.content.entity.ItemLaserEntity;
import vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColor;
import dev.xkmc.danmakuapi.content.spell.mover.DanmakuMover;
import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;
import vibe.liteming.gensokyodanmaku.content.spell.mover.MoverOwner;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;
import dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard;
import vibe.liteming.gensokyodanmaku.compat.ysm.YsmRenderOverrideTarget;
import vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationSignals;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Objects;

@SerialClass
public class ShooterEntity extends ProjectileHealthEntity implements LivingCardHolder, SpellCircleHolder, MoverOwner, YsmRenderOverrideTarget, DanmakuDeathModeHolder {

	public static AttributeSupplier.Builder createAttributes() {
		return LivingEntity.createLivingAttributes()
				.add(Attributes.MAX_HEALTH, 100.0)
				.add(Attributes.MOVEMENT_SPEED, 0.3)
				.add(Attributes.FOLLOW_RANGE, 32.0);
	}

	private static final EntityDataAccessor<String> YSM_MODEL_OVERRIDE = SynchedEntityData.defineId(ShooterEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<String> YSM_TEXTURE_OVERRIDE = SynchedEntityData.defineId(ShooterEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<String> YSM_ANIMATION_OVERRIDE = SynchedEntityData.defineId(ShooterEntity.class, EntityDataSerializers.STRING);
	private static final EntityDataAccessor<Integer> YSM_MODEL_OVERRIDE_UNTIL = SynchedEntityData.defineId(ShooterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> YSM_TEXTURE_OVERRIDE_UNTIL = SynchedEntityData.defineId(ShooterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> YSM_ANIMATION_OVERRIDE_UNTIL = SynchedEntityData.defineId(ShooterEntity.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<CompoundTag> YSM_SIGNALS = SynchedEntityData.defineId(ShooterEntity.class, EntityDataSerializers.COMPOUND_TAG);
	private final YsmPresentationSignals.Cache ysmSignalsCache = new YsmPresentationSignals.Cache();

	@SerialField
	private ShooterData data = ShooterData.EMPTY;
	@SerialField
	private DanmakuDeathMode danmakuDeathMode = DanmakuDeathMode.DRAIN;
	private final ArrayList<SimplifiedProjectile> emittedDanmaku = new ArrayList<>();
	private final ArrayList<ShooterEntity> childShooters = new ArrayList<>();
	private boolean deathDanmakuCleanupDone;
	private final float[] inheritedBulletDamage = new float[DanmakuItems.Bullet.values().length];
	private final float[] inheritedLaserDamage = new float[DanmakuItems.Laser.values().length];
	private boolean hasInheritedDamage;
	/** Runtime-only link to the non-spell's shared spawn budget and virtual output. */
	@Nullable
	private vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity nonSpellHost;
	@Nullable
	@SerialField
	public DanmakuMover mover = null;

	@Nullable
	private LivingEntity target;

	@Nullable
	@SerialField
	private SpellCard spellCard;

	public ShooterEntity(EntityType<? extends LivingEntity> type, Level level) {
		super(type, level);
	}

	@Override
	public DanmakuDeathMode getDanmakuDeathMode() {
		return danmakuDeathMode;
	}

	@Override
	public void setDanmakuDeathMode(DanmakuDeathMode mode) {
		danmakuDeathMode = Objects.requireNonNull(mode, "mode");
	}

	@Override
	public void die(DamageSource source) {
		super.die(source);
		if (dead) finishEmittedDanmaku();
	}

	@Override
	public void remove(RemovalReason reason) {
		if (reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED) {
			finishEmittedDanmaku();
		}
		super.remove(reason);
	}

	private void finishEmittedDanmaku() {
		if (level().isClientSide() || deathDanmakuCleanupDone) return;
		deathDanmakuCleanupDone = true;
		if (spellCard != null) spellCard.reset();
		for (var child : childShooters) {
			if (!child.isRemoved()) child.discard();
		}
		childShooters.clear();
		// The same list covers world entities and shots forwarded to a shared proxy.
		for (var projectile : emittedDanmaku) {
			if (getDanmakuDeathMode() == DanmakuDeathMode.CLEAR) {
				if (nonSpellHost == null || !nonSpellHost.eraseDanmaku(projectile)) {
					projectile.markErased(true);
				}
			} else {
				vibe.liteming.gensokyodanmaku.content.entity.danmaku.RetainedDanmakuOwner.retain(projectile);
			}
		}
		emittedDanmaku.clear();
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		super.defineSynchedData(builder);
		builder.define(YSM_MODEL_OVERRIDE, "");
		builder.define(YSM_TEXTURE_OVERRIDE, "");
		builder.define(YSM_ANIMATION_OVERRIDE, "");
		builder.define(YSM_MODEL_OVERRIDE_UNTIL, 0);
		builder.define(YSM_TEXTURE_OVERRIDE_UNTIL, 0);
		builder.define(YSM_ANIMATION_OVERRIDE_UNTIL, 0);
		builder.define(YSM_SIGNALS, new CompoundTag());
	}

	public void setup(@Nullable LivingEntity owner, @Nullable LivingEntity target, ShooterData data, SpellCard card) {
		setOwner(owner);
		this.target = target;
		this.data = data;
		this.spellCard = card;
		var ins = getAttribute(Attributes.MAX_HEALTH);
		if (ins != null) ins.setBaseValue(data.health());
	}

	@Override
	public boolean isPickable() {
		return data.targetable() && super.isPickable();
	}

	@Override
	public boolean isAttackable() {
		return data.targetable() && super.isAttackable();
	}

	@Override
	public TraceableEntity asTraceable() {
		return this;
	}

	@Override
	public int lifetime() {
		return data.life();
	}

	@Override
	public void serverAiStep() {
		if (spellCard != null && isAlive()) {
			spellCard.tick(this);
		}
	}

	@Override
	public void tick() {
		if (!level().isClientSide() && nonSpellHost != null && !nonSpellHost.isGenerating()) {
			discard();
			return;
		}
		super.tick();
		if (!level().isClientSide()) {
			emittedDanmaku.removeIf(projectile -> projectile.isRemoved() || !projectile.isValid());
			if (!isAlive()) finishEmittedDanmaku();
			expireYsmRenderOverride();
			vibe.liteming.gensokyodanmaku.compat.ysm.YsmPresentationRuntime.tick(this);
		}
	}

	@Override
	public long getYsmPresentationTime() {
		return level().getGameTime();
	}

	@Override
	public YsmPresentationSignals getYsmSignals() { return ysmSignalsCache.read(entityData.get(YSM_SIGNALS)); }

	@Override
	public void setYsmSignals(YsmPresentationSignals signals) { entityData.set(YSM_SIGNALS, signals.toTag()); }

	@Override
	protected ProjectileMovement updateVelocity(Vec3 vec, Vec3 pos) {
		if (mover != null) {
			return mover.move(new MoverInfo(tickCount, pos, vec, new dev.xkmc.danmakuapi.api.IDanmakuEntity() {
				@Override public float damage(Entity target) { return 0; }
				@Override public SimplifiedProjectile self() { return null; }
				@Override public TraceableEntity asTraceable() { return ShooterEntity.this; }
			}));
		}
		return super.updateVelocity(vec, pos);
	}

	// spell

	@Override
	public boolean shouldShowSpellCircle() {
		return true;
	}

	@Override
	public @Nullable ResourceLocation getSpellCircle() {
		return data.circle();
	}

	@Override
	public float getCircleSize(float pTick) {
		if (tickCount < 20) {
			return Mth.clamp((tickCount + pTick) / 20f, 0, 1);
		}
		if (deathTime > 0) {
			return Mth.clamp((20 - deathTime + pTick) / 20f, 0, 1);
		}
		return 1;
	}


	// card holder

	@Override
	public LivingEntity self() {
		return this;
	}

	@Override
	public LivingEntity shooter() {
		return getOwner() instanceof LivingEntity le ? le : this;
	}

	@Override
	public double casterPower() {
		Entity owner = getOwner();
		if (owner instanceof LivingCardHolder holder) return holder.casterPower();
		if (owner instanceof net.minecraft.world.entity.player.Player player) {
			return GrazeHelper.getEffectivePowerLevel(player);
		}
		return 0;
	}

	public void inheritDamageFrom(CardHolder holder) {
		hasInheritedDamage = true;
				for (DanmakuItems.Bullet type : DanmakuItems.Bullet.values()) {
			inheritedBulletDamage[type.ordinal()] = holder instanceof LivingCardHolder living ? living.getDamage(type) : type.damage();
		}
		for (DanmakuItems.Laser type : DanmakuItems.Laser.values()) {
			inheritedLaserDamage[type.ordinal()] = holder instanceof LivingCardHolder living ? living.getDamage(type) : type.damage();
		}
	}

	
	public ShooterEntity prepareShooter(ShooterData data, SpellCard spell) {
		ShooterEntity child = new ShooterEntity(vibe.liteming.gensokyodanmaku.init.registrate.GDMEntities.SHOOTER.get(), level());
		child.setup(this, target, data, spell);
		child.nonSpellHost = nonSpellHost;
		return child;
	}

	@Override
	public void shoot(SimplifiedProjectile danmaku) {
		// Opt in before the spawn is serialized, so observers also retain the
		// original owner when the shooter disappears during the projectile's life.
		if (getDanmakuDeathMode() == DanmakuDeathMode.DRAIN) {
			vibe.liteming.gensokyodanmaku.content.entity.danmaku.RetainedDanmakuOwner.retain(danmaku);
		}
		if (deathDanmakuCleanupDone && getDanmakuDeathMode() == DanmakuDeathMode.CLEAR) {
			danmaku.markErased(false);
			return;
		}
		if (nonSpellHost != null) nonSpellHost.shoot(danmaku);
		else LivingCardHolder.super.shoot(danmaku);
		if (!deathDanmakuCleanupDone && !danmaku.isRemoved() && danmaku.isValid()) {
			emittedDanmaku.add(danmaku);
		}
	}

	public void shoot(Entity danmaku) {
		if (danmaku instanceof SimplifiedProjectile sp) {
			shoot(sp);
		} else if (danmaku instanceof ShooterEntity child) {
			shoot(child);
		} else {
			level().addFreshEntity(danmaku);
		}
	}

	@Override
	public void shoot(ShooterEntity child) {
		if (child == null || child.isRemoved() || isRemoved()) return;
		childShooters.add(child);
		level().addFreshEntity(child);
	}

	@Override
	public ItemBulletEntity prepareDanmaku(int life, Vec3 vec, DanmakuBullet type, DyeColor color) {
		return ignoreSelf(LivingCardHolder.super.prepareDanmaku(life, vec, type, color));
	}

	@Override
	public ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 vec, float len, DanmakuLaser type, DyeColor color) {
		return ignoreSelf(LivingCardHolder.super.prepareLaser(life, pos, vec, len, type, color));
	}

	private <T extends SimplifiedProjectile> T ignoreSelf(T projectile) {
        if (projectile instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuBulletEntity bullet) bullet.ignoreEmitter(this);
        if (projectile instanceof vibe.liteming.gensokyodanmaku.content.entity.danmaku.RuntimeDanmakuLaserEntity laser) laser.ignoreEmitter(this);
		return projectile;
	}

	@Override
	public vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity prepareTextDanmaku(
			int life, Vec3 pos, Vec3 dir, float size, String text, int textColor) {
		return ignoreSelf(LivingCardHolder.super.prepareTextDanmaku(life, pos, dir, size, text, textColor));
	}

	@Override
	public @Nullable LivingEntity targetEntity() {
		return target;
	}

	@Override
	public float getDamage(DanmakuBullet type) {
		float configured = data.damage();
		if (configured > 0) return configured;
		if (hasInheritedDamage && type instanceof DanmakuItems.Bullet bullet) {
			return inheritedBulletDamage[bullet.ordinal()];
		}
		if (getOwner() instanceof LivingCardHolder holder) return holder.getDamage(type);
		return type.damage();
	}

	@Override
	public float getDamage(DanmakuLaser type) {
		float configured = data.damage();
		if (configured > 0) return configured;
		if (hasInheritedDamage && type instanceof DanmakuItems.Laser laser) {
			return inheritedLaserDamage[laser.ordinal()];
		}
		if (getOwner() instanceof LivingCardHolder holder) return holder.getDamage(type);
		return type.damage();
	}
	@Override
	public float getDamage() {
		float d = data.damage();
		if (d > 0) return d;
		if (getOwner() instanceof LivingEntity living) {
			return (float) living.getAttributeValue(Attributes.ATTACK_DAMAGE);
		}
		return 4.0f;
	}

	@Override
	public void setYsmRenderOverride(String modelId, String textureName, String animationHint, int duration, String clearTarget) {
		String model = YsmRenderOverrideTarget.normalizeYsmOverride(modelId);
		String texture = YsmRenderOverrideTarget.normalizeYsmOverride(textureName);
		String animation = YsmRenderOverrideTarget.normalizeYsmOverride(animationHint);
		if (!model.isBlank()) {
			entityData.set(YSM_MODEL_OVERRIDE, model);
		}
		if (!texture.isBlank()) {
			entityData.set(YSM_TEXTURE_OVERRIDE, texture);
		}
		if (!animation.isBlank()) {
			entityData.set(YSM_ANIMATION_OVERRIDE, animation);
		}
		int changedMask = YsmRenderOverrideTarget.changedMask(model, texture, animation);
		updateYsmFieldExpirations(changedMask, YsmRenderOverrideTarget.clearMask(clearTarget, changedMask), duration);
	}

	@Override
	public void clearYsmRenderOverride(String target) {
		clearYsmRenderOverride(YsmRenderOverrideTarget.clearMask(target, YSM_CLEAR_ALL));
	}

	private void clearYsmRenderOverride(int mask) {
		if ((mask & YSM_CLEAR_MODEL) != 0) {
			entityData.set(YSM_MODEL_OVERRIDE, "");
			entityData.set(YSM_MODEL_OVERRIDE_UNTIL, 0);
		}
		if ((mask & YSM_CLEAR_TEXTURE) != 0) {
			entityData.set(YSM_TEXTURE_OVERRIDE, "");
			entityData.set(YSM_TEXTURE_OVERRIDE_UNTIL, 0);
		}
		if ((mask & YSM_CLEAR_ANIMATION) != 0) {
			entityData.set(YSM_ANIMATION_OVERRIDE, "");
			entityData.set(YSM_ANIMATION_OVERRIDE_UNTIL, 0);
		}
	}

	@Override
	public boolean hasYsmRenderOverride() {
		return hasActiveYsmField(YSM_MODEL_OVERRIDE, YSM_MODEL_OVERRIDE_UNTIL) ||
				hasActiveYsmField(YSM_TEXTURE_OVERRIDE, YSM_TEXTURE_OVERRIDE_UNTIL) ||
				hasActiveYsmField(YSM_ANIMATION_OVERRIDE, YSM_ANIMATION_OVERRIDE_UNTIL);
	}

	@Override
	public String getYsmModelOverride() {
		return hasActiveYsmField(YSM_MODEL_OVERRIDE, YSM_MODEL_OVERRIDE_UNTIL) ? entityData.get(YSM_MODEL_OVERRIDE) : "";
	}

	@Override
	public String getYsmTextureOverride() {
		return hasActiveYsmField(YSM_TEXTURE_OVERRIDE, YSM_TEXTURE_OVERRIDE_UNTIL) ? entityData.get(YSM_TEXTURE_OVERRIDE) : "";
	}

	@Override
	public String getYsmAnimationOverride() {
		return hasActiveYsmField(YSM_ANIMATION_OVERRIDE, YSM_ANIMATION_OVERRIDE_UNTIL) ? entityData.get(YSM_ANIMATION_OVERRIDE) : "";
	}

	@Override
	public int getYsmOverrideTicksRemaining() {
		if (level().isClientSide()) {
			return 0;
		}
		int remaining = 0;
		remaining = mergeYsmRemaining(remaining, entityData.get(YSM_MODEL_OVERRIDE_UNTIL));
		remaining = mergeYsmRemaining(remaining, entityData.get(YSM_TEXTURE_OVERRIDE_UNTIL));
		remaining = mergeYsmRemaining(remaining, entityData.get(YSM_ANIMATION_OVERRIDE_UNTIL));
		return remaining;
	}

	@Override
	public String describeYsmRenderOverride() {
		if (!hasYsmRenderOverride()) {
			return "none";
		}
		return "model=" + displayYsmOverride(YSM_MODEL_OVERRIDE, YSM_MODEL_OVERRIDE_UNTIL) +
				", texture=" + displayYsmOverride(YSM_TEXTURE_OVERRIDE, YSM_TEXTURE_OVERRIDE_UNTIL) +
				", animation=" + displayYsmOverride(YSM_ANIMATION_OVERRIDE, YSM_ANIMATION_OVERRIDE_UNTIL);
	}

	private boolean hasActiveYsmField(EntityDataAccessor<String> field, EntityDataAccessor<Integer> untilField) {
		return !entityData.get(field).isBlank() && !isYsmFieldExpired(untilField);
	}

	private boolean isYsmFieldExpired(EntityDataAccessor<Integer> untilField) {
		if (level().isClientSide()) {
			return false;
		}
		int until = entityData.get(untilField);
		return until > 0 && tickCount >= until;
	}

	private int mergeYsmRemaining(int current, int until) {
		if (until <= tickCount) {
			return current;
		}
		int remaining = until - tickCount;
		return current <= 0 ? remaining : Math.min(current, remaining);
	}

	private String displayYsmOverride(EntityDataAccessor<String> field, EntityDataAccessor<Integer> untilField) {
		String value = entityData.get(field);
		if (value.isBlank()) {
			return "(keep)";
		}
		int until = entityData.get(untilField);
		if (level().isClientSide()) {
			return until > 0 ? value + " (timed)" : value;
		}
		return until > 0 && tickCount < until ? value + " (" + (until - tickCount) + "t)" : value;
	}

	private void updateYsmFieldExpirations(int changedMask, int expireMask, int duration) {
		int until = duration > 0 ? tickCount + duration : 0;
		updateYsmFieldExpiration(YSM_CLEAR_MODEL, changedMask, expireMask, until, YSM_MODEL_OVERRIDE_UNTIL);
		updateYsmFieldExpiration(YSM_CLEAR_TEXTURE, changedMask, expireMask, until, YSM_TEXTURE_OVERRIDE_UNTIL);
		updateYsmFieldExpiration(YSM_CLEAR_ANIMATION, changedMask, expireMask, until, YSM_ANIMATION_OVERRIDE_UNTIL);
	}

	private void updateYsmFieldExpiration(int bit, int changedMask, int expireMask, int until, EntityDataAccessor<Integer> untilField) {
		if ((changedMask & bit) != 0 || (expireMask & bit) != 0) {
			entityData.set(untilField, (expireMask & bit) != 0 ? until : 0);
		}
	}

	private void expireYsmRenderOverride() {
		int mask = 0;
		if (isYsmFieldExpired(YSM_MODEL_OVERRIDE_UNTIL)) {
			mask |= YSM_CLEAR_MODEL;
		}
		if (isYsmFieldExpired(YSM_TEXTURE_OVERRIDE_UNTIL)) {
			mask |= YSM_CLEAR_TEXTURE;
		}
		if (isYsmFieldExpired(YSM_ANIMATION_OVERRIDE_UNTIL)) {
			mask |= YSM_CLEAR_ANIMATION;
		}
		if (mask != 0) {
			clearYsmRenderOverride(mask);
		}
	}

	// data

	public void addAdditionalSaveData(CompoundTag nbt) {
		super.addAdditionalSaveData(nbt);
		nbt.put("auto-serial", Objects.requireNonNull(new TagCodec(level().registryAccess()).toTag(new CompoundTag(), this)));
	}

	public void readAdditionalSaveData(CompoundTag nbt) {
		super.readAdditionalSaveData(nbt);
		if (nbt.contains("auto-serial")) {
			Wrappers.run(() -> new TagCodec(level().registryAccess()).fromTag(nbt.getCompound("auto-serial"), getClass(), this));
		}
	}

	@Override
	public void writeSpawnData(net.minecraft.network.RegistryFriendlyByteBuf buffer) {
		super.writeSpawnData(buffer);
		PacketCodec.to(buffer, this);
	}

	@Override
	public void readSpawnData(net.minecraft.network.RegistryFriendlyByteBuf additionalData) {
		super.readSpawnData(additionalData);
		PacketCodec.from(additionalData, getClass(), Wrappers.cast(this));
	}


	public void bindNonSpellHost(vibe.liteming.gensokyodanmaku.content.entity.danmaku.DanmakuProxyEntity host) {
		nonSpellHost = host;
	}
}
