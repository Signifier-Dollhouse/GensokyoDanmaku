package vibe.liteming.gensokyodanmaku.content.entity.danmaku;

import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import dev.xkmc.l2serial.serialization.marker.SerialClass;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import vibe.liteming.gensokyodanmaku.content.spell.action.HitBehavior;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellHitContext;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Item bullet with authoritative data-driven hit callbacks. */
@SerialClass
public class RuntimeDanmakuBulletEntity extends ItemBulletEntity {
	private boolean blockCollision = true;
	private final Set<UUID> hitEntities = new HashSet<>();

	public RuntimeDanmakuBulletEntity(EntityType<? extends ItemBulletEntity> type, Level level) { super(type, level); }
	public RuntimeDanmakuBulletEntity(EntityType<? extends ItemBulletEntity> type, LivingEntity owner, Level level) { super(type, owner, level); }

	@Override
	public void tick() {
		super.tick();
		if (!level().isClientSide() && isValid()) RuntimeDanmakuSupport.runTrail(this);
	}

	@Override
	public boolean checkBlockHit() {
		return blockCollision && super.checkBlockHit();
	}

	@Override
	public boolean canHitEntity(Entity target) {
		if (!super.canHitEntity(target)) return false;
		Entity owner = getOwner();
		if (owner instanceof Player player && target instanceof LivingEntity living) {
			return vibe.liteming.gensokyodanmaku.content.capability.GrazeCapability.HOLDER
					.get(player).canPlayerDanmakuHit(living);
		}
		return true;
	}

	@Override
	public void onHitEntity(EntityHitResult result) {
		if (level().isClientSide()) return;
		if (!hitEntities.add(result.getEntity().getUUID())) return;
		RuntimeDanmakuSupport.hurtTarget(this, result);
		DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get(this);
		SpellHitContext context = RuntimeDanmakuSupport.context(this, SpellHitContext.HitType.ENTITY,
				new net.minecraft.world.phys.Vec3(xOld, yOld, zOld), result.getLocation(), position(),
				net.minecraft.world.phys.Vec3.ZERO,
				getDeltaMovement(), result.getEntity());
		if (data != null && data.onHitEntity != null && data.onHitEntity.hasRuntimeContext()) {
			data.onHitEntity.executeEntityHit(context);
		}
		HitBehavior behavior = context.isTerminal() ? null : data == null ? HitBehavior.CONTINUE : data.hitBehaviorEntity;
		if (context.disposition() == SpellHitContext.HitDisposition.DISCARD || behavior == HitBehavior.DISCARD) markErased(false);
		else if (context.disposition() == SpellHitContext.HitDisposition.EXPIRE || behavior == HitBehavior.EXPIRE) {
			RuntimeDanmakuSupport.runExpiry(this, context, data);
			markErased(false);
		}
	}

	@Override
	protected void onHitBlock(BlockHitResult result) {
		if (level().isClientSide()) return;
		DanmakuEntityHelper.ProjectileData data = DanmakuEntityHelper.get(this);
		SpellHitContext context = RuntimeDanmakuSupport.context(this, SpellHitContext.HitType.BLOCK,
				new net.minecraft.world.phys.Vec3(xOld, yOld, zOld), result.getLocation(), position(),
				new net.minecraft.world.phys.Vec3(result.getDirection().getNormal().getX(),
						result.getDirection().getNormal().getY(), result.getDirection().getNormal().getZ()),
				getDeltaMovement(), null);
		if (data != null && data.onHitBlock != null && data.onHitBlock.hasRuntimeContext()) data.onHitBlock.executeBlockHit(context);
		HitBehavior behavior = context.isTerminal() ? null : data == null ? HitBehavior.CONTINUE : data.hitBehaviorBlock;
		if (context.disposition() == SpellHitContext.HitDisposition.CONTINUE || behavior == HitBehavior.CONTINUE) {
			blockCollision = false;
			return;
		}
		if (context.disposition() == SpellHitContext.HitDisposition.EXPIRE || behavior == HitBehavior.EXPIRE) {
			RuntimeDanmakuSupport.runExpiry(this, context, data);
		}
		markErased(false);
	}
}
