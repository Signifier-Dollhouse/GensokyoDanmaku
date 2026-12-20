package vibe.liteming.gensokyodanmaku.content.spell.action;

import vibe.liteming.gensokyodanmaku.content.entity.danmaku.TextDanmakuEntity;
import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.DanmakuEntityHelper;
import vibe.liteming.gensokyodanmaku.util.GlyphRuns;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.xkmc.danmakuapi.content.entity.DanmakuHelper;
import vibe.liteming.gensokyodanmaku.content.spell.definition.AimMode;
import vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuDamageType;
import vibe.liteming.gensokyodanmaku.content.spell.definition.MoverConfig;
import vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProvider;
import vibe.liteming.gensokyodanmaku.content.spell.definition.OriginConfig;
import vibe.liteming.gensokyodanmaku.content.spell.runtime.SpellContext;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import vibe.liteming.gensokyodanmaku.content.spell.util.SpellTextResolver;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Data-driven action to fire a text danmaku — text is rendered along its flight direction.
 * <p>
 * When {@code per_char} is true, each character becomes its own danmaku entity so they can
 * scatter with independent movers.
 */
public record FireTextDanmakuAction(
		String text,
		int textColor,
		boolean perChar,
		NumberProvider lifetime,
		NumberProvider size,
		NumberProvider angleOffset,
		NumberProvider elevation,
		NumberProvider roll,
		AimMode aimMode,
		OriginConfig origin,
		Optional<MoverConfig> mover,
		int setupPrepare,
		int setupStart,
		int setupEnd,
		Optional<DanmakuDamageType> damageType
) implements SpellAction {

	public static final float DEFAULT_SIZE = TextDanmakuEntity.DEFAULT_SIZE;

	public static float computeAutoLength(String text, float size) {
		return TextDanmakuEntity.computeAutoLength(text, size);
	}

	public static final Codec<FireTextDanmakuAction> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("text").forGetter(FireTextDanmakuAction::text),
			Codec.INT.optionalFieldOf("text_color", 0xFFFFFFFF).forGetter(FireTextDanmakuAction::textColor),
			Codec.BOOL.optionalFieldOf("per_char", false).forGetter(FireTextDanmakuAction::perChar),
			NumberProvider.CODEC.fieldOf("lifetime").forGetter(FireTextDanmakuAction::lifetime),
			NumberProvider.CODEC.optionalFieldOf("size", NumberProvider.constant(DEFAULT_SIZE)).forGetter(FireTextDanmakuAction::size),
			NumberProvider.CODEC.optionalFieldOf("angle_offset", NumberProvider.constant(0)).forGetter(FireTextDanmakuAction::angleOffset),
			NumberProvider.CODEC.optionalFieldOf("elevation", NumberProvider.constant(0)).forGetter(FireTextDanmakuAction::elevation),
			NumberProvider.CODEC.optionalFieldOf("roll", NumberProvider.constant(0)).forGetter(FireTextDanmakuAction::roll),
			AimMode.CODEC.optionalFieldOf("aim_mode", new AimMode.AimModes.Target()).forGetter(FireTextDanmakuAction::aimMode),
			OriginConfig.CODEC.optionalFieldOf("origin", OriginConfig.caster()).forGetter(FireTextDanmakuAction::origin),
			MoverConfig.CODEC.optionalFieldOf("mover").forGetter(FireTextDanmakuAction::mover),
			Codec.INT.optionalFieldOf("setup_prepare", 0).forGetter(FireTextDanmakuAction::setupPrepare),
			Codec.INT.optionalFieldOf("setup_start", 0).forGetter(FireTextDanmakuAction::setupStart),
			Codec.INT.optionalFieldOf("setup_end", 0).forGetter(FireTextDanmakuAction::setupEnd),
			DanmakuDamageType.CODEC.optionalFieldOf("damage_type").forGetter(FireTextDanmakuAction::damageType)
	).apply(i, FireTextDanmakuAction::new));

	private FireTextDanmakuAction copy(String t, int tc, boolean pc, NumberProvider lt, NumberProvider sz, NumberProvider ao, NumberProvider el, NumberProvider rl, AimMode am, OriginConfig o, Optional<MoverConfig> m, int sp, int ss, int se, Optional<DanmakuDamageType> dt) {
		return new FireTextDanmakuAction(t, tc, pc, lt, sz, ao, el, rl, am, o, m, sp, ss, se, dt);
	}
	public FireTextDanmakuAction withText(String v) { return copy(v, textColor, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withTextColor(int v) { return copy(text, v, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withPerChar(boolean v) { return copy(text, textColor, v, lifetime, size, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withLifetime(NumberProvider v) { return copy(text, textColor, perChar, v, size, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withSize(NumberProvider v) { return copy(text, textColor, perChar, lifetime, v, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withAngleOffset(NumberProvider v) { return copy(text, textColor, perChar, lifetime, size, v, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withElevation(NumberProvider v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, v, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withRoll(NumberProvider v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, v, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withAimMode(AimMode v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, roll, v, origin, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withOrigin(OriginConfig v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, v, mover, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withMover(Optional<MoverConfig> v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, origin, v, setupPrepare, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withSetupPrepare(int v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, origin, mover, v, setupStart, setupEnd, damageType); }
	public FireTextDanmakuAction withSetupStart(int v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, v, setupEnd, damageType); }
	public FireTextDanmakuAction withSetupEnd(int v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, v, damageType); }
	public FireTextDanmakuAction withDamageType(Optional<DanmakuDamageType> v) { return copy(text, textColor, perChar, lifetime, size, angleOffset, elevation, roll, aimMode, origin, mover, setupPrepare, setupStart, setupEnd, v); }

	@Override
	public void execute(SpellContext ctx) {
		if (mover.isPresent() && mover.get().missingVector(ctx)) return;
		if (text == null || text.isEmpty()) return;

		CardHolder holder = ctx.holder();
		int life = (int) lifetime.get(ctx);
		if (life <= 0 || LaserTiming.total(life, setupPrepare, setupStart, setupEnd) < 0) return;
		float sizeVal = (float) size.get(ctx);
		double angle = angleOffset.get(ctx);
		double elev = elevation.get(ctx);
		float rollDeg = (float) roll.get(ctx);

		Vec3 originPos = origin.resolve(ctx);
		Vec3 baseDir = aimMode.getBaseDirection(ctx, originPos);

		double originRot = origin.rotation().get(ctx);
		if (originRot != 0) {
			double rad = Math.toRadians(originRot);
			double cos = Math.cos(rad), sin = Math.sin(rad);
			baseDir = new Vec3(
					baseDir.x * cos - baseDir.z * sin,
					baseDir.y,
					baseDir.x * sin + baseDir.z * cos
			);
		}

		Vec3 dir;
		if (angle != 0 || elev != 0) {
			var ori = DanmakuHelper.getOrientation(baseDir);
			dir = ori.rotateDegrees(angle, elev);
		} else {
			dir = baseDir;
		}

		// Resolve text placeholders
		String resolvedText = SpellTextResolver.resolve(text, ctx);

		if (perChar) {
			var chars = splitCodePoints(resolvedText);
			if (chars.length == 0) return;
			for (int idx = 0; idx < chars.length; idx++) {
				String ch = chars[idx];
				String back = chars[chars.length - 1 - idx];
				float charLen = computeAutoLength(ch, sizeVal);
				// Keep per-char spacing consistent with the single-entity variant:
				// the first glyph starts nearest the origin and extends forward in text order.
				Vec3 charPos = originPos.add(dir.scale(charLen * (idx + 0.5)));
				spawn(ctx, holder, life, charPos, dir, baseDir, sizeVal, ch, back, rollDeg);
			}
		} else {
			spawn(ctx, holder, life, originPos, dir, baseDir, sizeVal, resolvedText, resolvedText, rollDeg);
		}
	}

	private static String[] splitCodePoints(String text) {
		return GlyphRuns.split(text);
	}

	

	private void spawn(SpellContext ctx, CardHolder holder, int life, Vec3 pos, Vec3 dir, Vec3 baseDir, float size, String str, String backStr, float rollDeg) {
		LivingCardHolder living = holder instanceof LivingCardHolder lch
				? lch : new TrailCardHolder(holder, pos, dir);
		var e = living.prepareTextDanmaku(life, pos, dir, size, str, textColor);
		e.backText = backStr;
		e.perChar = perChar;
		e.roll = rollDeg;
		var data = DanmakuEntityHelper.getOrCreate(e);
		data.damageTypeOverride = damageType.orElse(null);
		data.color = new vibe.liteming.gensokyodanmaku.content.spell.definition.DanmakuColor(textColor);
		data.callbackLifetime = life;
		data.visualScale = size;
		e.setupTime(setupPrepare, setupStart, life, setupEnd);
		if (mover.isPresent()) {
			Vec3 casterPos = holder.self() != null ? holder.self().position() : pos;
			MoverConfig moverConfig = mover.get();
			Vec3 targetPos = moverConfig.resolveTargetPos(ctx, pos);
			e.mover = moverConfig.create(ctx, pos, dir, baseDir, targetPos, casterPos);
			e.setBeamStart(MoverConfig.spawnPosition(e.mover, pos, dir));
		}
		holder.shoot(e);
	}

}
