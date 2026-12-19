package vibe.liteming.gensokyodanmaku.content.spell.runtime;

import com.mojang.serialization.JsonOps;
import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.content.entity.ItemBulletEntity;
import dev.xkmc.danmakuapi.content.spell.mover.RectMover;
import dev.xkmc.danmakuapi.init.registrate.DanmakuItems;
import dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import vibe.liteming.gensokyodanmaku.content.spell.SpellTestBootstrap;
import vibe.liteming.gensokyodanmaku.content.spell.game.MigratedSpellCards;
import vibe.liteming.gensokyodanmaku.content.spell.action.*;
import vibe.liteming.gensokyodanmaku.content.spell.analysis.*;
import vibe.liteming.gensokyodanmaku.content.spell.definition.*;
import vibe.liteming.gensokyodanmaku.content.spell.difficulty.*;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.DodgePilot;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.PilotProfile;
import vibe.liteming.gensokyodanmaku.content.spell.pilot.predict.ObservedMotionProvider;
import vibe.liteming.gensokyodanmaku.content.spell.preview.PreviewCardHolder;
import vibe.liteming.gensokyodanmaku.content.spell.preview.VirtualSpellScene;
import net.minecraft.world.phys.Vec3;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterEntity;
import vibe.liteming.gensokyodanmaku.content.spell.spellcard.LivingCardHolder;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.Level;
import sun.misc.Unsafe;

import java.util.*;

/** World-free regression of actual Codec freezing, player gates and segment clocks. */
public final class CertificationRuntimeTest {
	private static final ResourceLocation START = ResourceLocation.fromNamespaceAndPath("p0", "start");
	private static final ResourceLocation NEXT = ResourceLocation.fromNamespaceAndPath("p0", "next");
	private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("p0", "other");
	private static int checks;
	private static Caster caster;

	public static void main(String[] args) throws Exception {
		if (SpellTestBootstrap.enter(CertificationRuntimeTest.class, args)) return;
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
		var field = Unsafe.class.getDeclaredField("theUnsafe");
		field.setAccessible(true);
		var unsafe = (Unsafe) field.get(null);
		caster = (Caster) unsafe.allocateInstance(Caster.class);
		caster.setUUID(UUID.randomUUID());
		caster.health = 20;
		caster.world = (ServerLevel) unsafe.allocateInstance(ServerLevel.class);
		var ordinary = SpellCardType.NORMAL;
		var timed = SpellCardType.TIMEOUT_SPELL;
		var phase = new SpellActions.ForcePhase(NEXT, false);
		var spell = new SpellActions.ForceSpell(OTHER, false);
		check(plan(card(ordinary, 0, null, null)).totalDurationTicks() == 0, "untimed break card");
		try {
			plan(card(timed, 0, null, null));
			throw new AssertionError("zero-duration survival accepted");
		} catch (IllegalArgumentException expected) {
			check(expected.getMessage().contains("positive duration"), "survival requires time");
		}
		var old = card(timed, 20, null, phase);
		var live = definition(OTHER, NEXT, SpellItemForm.NONE, Map.of(NEXT, phase(NEXT, 7, 80, null, null)));
		SpellRegistry.register(live);
		try {
			var standalone = SpellRuntime.forPlayerCast(old, null, true);
			check(standalone.resolveDefinition(OTHER) == null && standalone.resolveDefinition(START) == old, "v0 root only");
			check(SpellRuntime.forPlayerCast(old, null, false).resolveDefinition(OTHER) == live, "unissued registry lookup");
			var frozen = plan(card(timed, 20, spell, null));
			var runtime = SpellRuntime.forPlayerCast(frozen.rootDefinition(), frozen, true);
			check(runtime.resolveDefinition(OTHER) == frozen.resolve(OTHER) && runtime.resolveDefinition(OTHER) != live, "frozen completion");
		} finally {
			SpellRegistry.clear();
		}
		check(plan(old).totalDurationTicks() == 20, "ignore unused break path");
		check(SpellHealthPlan.analyzeLegacyBundle(old, id -> null).totalDurationTicks() == 200, "old certificate");
		for (var edge : List.<SpellAction>of(phase, spell)) {
			var normal = plan(card(ordinary, 20, null, edge));
			var survival = plan(card(timed, 20, edge, null));
			check(normal.totalDurationTicks() == 200 && survival.totalDurationTicks() == 200, "quoted route");
			for (int level : new int[]{1, 4}) {
				Host host = new Host(normal, level);
				check(host.runtime.triggerSpellHealthBreak(host), "actual change at level " + level);
				check(host.runtime.getSpellMaxHealth() == 13 && host.runtime.getSpellHealthCompleted() == 10, "new bar");
				check(host.runtime.permissionLevel() == level, "inherited permission");
				Host clock = new Host(survival, level);
				clock.advance(19);
				check(clock.runtime.getSpellMaxHealth() == 10 && clock.timeout == -1, "before boundary");
				clock.advance(1);
				check(clock.runtime.getSpellMaxHealth() == 13 && clock.timeout == -1, "20 ticks");
				var secondSegment = SpellProgressSnapshot.fromRuntime(clock.runtime, clock.runtime.getSpellMaxHealth());
				check(secondSegment.health() == 13 && secondSegment.segmentMaxHealth() == 13
						&& secondSegment.completedHealth() == 10 && secondSegment.totalRemainingHealth() == 13,
						"timeout transition resets projected bar to the new segment");
				clock.advance(179);
				check(clock.timeout == -1, "199 ticks");
				clock.advance(1);
				check(clock.timeout == 200, "final timeout");
			}
			Host revoked = new Host(normal, 1);
			revoked.runtime.setPermissionLevel(0);
			check(!revoked.runtime.triggerSpellHealthBreak(revoked) && revoked.runtime.getSpellMaxHealth() == 10, "revoked");
			Host denied = new Host(survival, 4);
			try {
				SpellCapabilityPolicies.setPolicy(edge == phase ? SpellCapability.FORCE_PHASE : SpellCapability.FORCE_SPELL,
						SpellCapabilityPolicy.DENY);
				denied.advance(20);
				check(denied.timeout == -1 && denied.failed && denied.runtime.getSpellMaxHealth() == 10, "denied transition");
			} finally {
				SpellCapabilityPolicies.clearOverrides();
			}
		}
		preview(unsafe, card(timed, 2, phase, null));
		var host = new Host(plan(card(ordinary, 20, null, phase)), 1);
		host.context().executeList(List.of(phase));
		check(host.runtime.getCurrentPhaseId().equals(START), "free force_phase remains restricted");
		host.runtime.setSpellHealth(10, 20, null, new SpellActions.ForcePhase(NEXT, true));
		check(!host.runtime.triggerSpellHealthBreak(host), "mismatched clear flag");
		vibe.liteming.gensokyodanmaku.content.item.danmaku.ProxyStartTest.run();
		vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationStorageTest.run(unsafe, plan(old));
		vibe.liteming.gensokyodanmaku.content.spell.certification.CertificationQuoteTest.run(unsafe,
				(type, ticks) -> plan(card(type, ticks, null, null)));
		testMarisaVortex(unsafe);
		System.out.println("CertificationRuntimeTest passed " + checks + " + proxy, storage and quote tests");
	}

	private static void testMarisaVortex(Unsafe unsafe) throws Exception {
		var original = MigratedSpellCards.marisa();
		var definition = SpellDefinition.CODEC.parse(JsonOps.INSTANCE,
				SpellDefinition.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow()).getOrThrow();
		check(definition.phases.keySet().equals(original.phases.keySet()), "Marisa phase IDs survive the Codec");
		check(definition.phases.size() == 3 && !definition.hasLegacyTicker(), "Marisa retains existing GD phase IDs");

		var runtime = new SpellRuntime(definition);
		var preview = (MarisaPreview) unsafe.allocateInstance(MarisaPreview.class);
		preview.sample = (MarisaBullet) unsafe.allocateInstance(MarisaBullet.class);
		preview.random = RandomSource.create(1234);
		preview.origin = new Vec3(2, 15, 8);
		preview.aim = new Vec3(13, 9, -12);
		var ctx = new SpellContext(preview, definition, runtime, DifficultyModifiers.DEFAULT);

		runtime.tickCurrentPhase(ctx, 0);
		check(preview.emissions == 0 && runtime.getVariable("cooldown") == 150,
				"the ordinary Marisa scheduler queues Black Hole for the next tick");
		for (int age = 0; age <= 121; age++) {
			preview.age = age;
			preview.aim = preview.aim.add(.05, -.01, .02);
			if (age == 120) caster.health = 1;
			int before = preview.emissions;
			runtime.tickCurrentPhase(ctx, age + 1);
			check(preview.emissions - before == (age <= 120 ? 20 : 0), "Black Hole emission count at " + age);
		}
		caster.health = 20;
		check(preview.emissions == 2420, "Black Hole retains 121 ticks of 20 bullets");

		var mirror = (ShooterEntity) unsafe.allocateInstance(ShooterEntity.class);
		((LivingCardHolder) preview).shoot(mirror);
		check(preview.previewShooter == mirror, "mirror spawn stays in the preview's local entity path");
	}

	private static SpellHealthPlan plan(SpellDefinition root) {
		return SpellHealthPlan.analyze(root, id -> id.equals(OTHER) ? definition(OTHER, NEXT,
				SpellItemForm.NONE, Map.of(NEXT, phase(NEXT, 13, 180, null, null))) : null);
	}

	private static SpellDefinition card(SpellCardType type, int ticks, SpellAction timeout, SpellAction broken) {
		var form = new SpellItemForm(false, 0, false, Optional.empty(), false, 0, 0, type, false);
		return definition(START, START, form, Map.of(START, phase(START, 10, ticks, timeout, broken),
				NEXT, phase(NEXT, 13, 180, null, null)));
	}

	private static SpellDefinition definition(ResourceLocation id, ResourceLocation entry, SpellItemForm form,
			Map<ResourceLocation, PhaseDefinition> phases) {
		return new SpellDefinition(id, new SpellDisplay("Clock", "", Optional.empty(), Optional.empty()),
				form, entry, phases, DifficultyProfile.DEFAULT);
	}

	private static PhaseDefinition phase(ResourceLocation id, int hp, int ticks, SpellAction timeout, SpellAction broken) {
		var init = new SetSpellHealthAction(SetSpellHealthAction.Mode.SET, NumberProvider.constant(hp),
				NumberProvider.constant(ticks), Optional.ofNullable(timeout), Optional.ofNullable(broken));
		return new PhaseDefinition(id, List.of(init), List.of(), List.of(), List.of(), List.of());
	}

	private static void check(boolean value, String name) {
		if (!value) throw new AssertionError(name);
		checks++;
	}

	/** Skip the client world and rendering only. The scene drives its own timer and real runtime. */
	private static void preview(Unsafe unsafe, SpellDefinition definition) throws Exception {
		var scene = (Scene) unsafe.allocateInstance(Scene.class);
		var holder = (Holder) unsafe.allocateInstance(Holder.class);
		scene.set("holder", holder);
		scene.set("definition", definition);
		scene.set("runtime", new SpellRuntime(definition));
		scene.set("pilot", new DodgePilot(PilotProfile.ENHANCED));
		scene.set("observedProvider", new ObservedMotionProvider());
		holder.setOnPhaseSwitch(scene::switchPreviewPhase);
		scene.setTargetPos(new Vec3(1, 2, 3));
		scene.moveTarget(new Vec3(0, 1, -1));
		check(scene.getTargetPos().equals(new Vec3(1, 3, 2)), "local target movement");
		for (int i = 0; i < 2; i++) {
			int frames = i == 0 ? 4 : 2;
			scene.setSpeedIndex(i);
			scene.reset();
			scene.play();
			for (int j = 0; j < frames - 1; j++) scene.tick();
			check(scene.getTotalTick() == 0, "fractional first tick");
			scene.pause();
			scene.tick();
			check(scene.getTotalTick() == 0, "pause stops clock");
			scene.togglePlayPause();
			scene.tick();
			check(scene.getTotalTick() == 1 && scene.getRuntime().getSpellMaxHealth() == 10, "resume fraction");
			scene.tick();
			scene.reset();
			scene.play();
			for (int j = 0; j < frames - 1; j++) scene.tick();
			check(scene.getTotalTick() == 0, "reset clears fraction");
			scene.resetToPhase(START);
			scene.play();
			for (int j = 0; j < frames - 1; j++) scene.tick();
			check(scene.getTotalTick() == 0, "phase reset clears fraction");
			scene.tick();
			scene.step();
			check(!scene.isPlaying() && scene.getTotalTick() == 2 && scene.getCurrentPhaseId().equals(NEXT)
					&& scene.getRuntime().getSpellMaxHealth() == 13, "step through preview timeout");
		}
		scene.setSpeedIndex(4);
		holder.trip = true;
		scene.play();
		scene.tick();
		check(!scene.isPlaying() && scene.getTotalTick() == 3, "4x safety stop has no extra ticks");
	}

	private static final class Scene extends VirtualSpellScene {
		Scene() { super(null); }
		@Override public void releaseYsmPreview() {}
		void set(String name, Object value) throws Exception {
			var field = VirtualSpellScene.class.getDeclaredField(name);
			field.setAccessible(true);
			field.set(this, value);
		}
	}

	private static final class Holder extends PreviewCardHolder {
		boolean trip;
		Vec3 target;
		Holder() { super(null); }
		@Override public LivingEntity self() { return caster; }
		@Override public int beginPreviewAction(SpellAction action) { return -1; }
		@Override public void setCasterHealth(float ratio) {}
		long age;
		@Override public boolean canMutateYsmPresentation() { return false; }
		@Override public long getYsmPresentationTime() { return age; }
		@Override public void tick() { age++; }
		@Override public void clear() {}
		@Override public void clearYsmRenderOverride(String target) {}
		@Override public void setTargetCenter(Vec3 value) { target = value; }
		@Override public Vec3 getTargetCenter() { return target; }
		@Override public Vec3 getTargetFeetPos() { return target; }
		@Override public boolean isSafetyTripped() { return trip; }
	}

	private static final class Caster extends Cow {
		ServerLevel world;
		Caster() { super(null, null); }
		@Override public Level level() { return world; }
		float health;
		@Override public float getHealth() { return health; }
		@Override public void setDeltaMovement(Vec3 value) {}
		@Override public Vec3 getDeltaMovement() { return Vec3.ZERO; }
		@Override public double getAttributeValue(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) { return 20; }
	}

	private static final class MarisaPreview extends PreviewCardHolder {
		private static final DyeColor[] COLORS = {DyeColor.RED, DyeColor.YELLOW, DyeColor.GREEN, DyeColor.CYAN, DyeColor.BLUE};
		Vec3 origin, aim;
		int age, emissions;
		RandomSource random;
		MarisaBullet sample;
		Entity previewShooter;

		MarisaPreview() { super(null); }

		@Override public LivingEntity self() { return caster; }
		@Override public Vec3 center() { return origin; }
		@Override public Vec3 target() { return aim; }
		@Override public Vec3 forward() { return aim.subtract(origin).normalize(); }
		@Override public void setCasterCenter(Vec3 center) { origin = center; }
		@Override public RandomSource random() { return random; }
		@Override public int beginPreviewAction(SpellAction action) { return -1; }

		@Override
		public ItemBulletEntity prepareDanmaku(int life, Vec3 velocity, DanmakuBullet type, DyeColor color) {
			int arm = emissions % 20 / 4;
			int pair = emissions % 4 / 2;
			int index = emissions % 2;
			var forward = forward();
			var up = new Vec3(0, 1, 0).subtract(forward.scale(forward.y)).normalize();
			var side = forward.cross(up);
			double positionAngle = Math.toRadians(age * 7 + 72 * arm + 24 * pair);
			double velocityAngle = Math.toRadians(age * -4 + 72 * index + 24 * pair);
			double speed = (.35 + pair * .2 + Math.sin(age * .1 + arm) * .15) * .8 * (age < 40 ? .1 : .8);
			sample.expectedOrigin = origin.add(forward.scale(-24))
					.add(up.scale(Math.cos(positionAngle)).add(side.scale(Math.sin(positionAngle))).scale(age * .2));
			sample.expectedVelocity = up.scale(Math.cos(velocityAngle)).add(side.scale(Math.sin(velocityAngle))).scale(speed);
			sample.expectedAcceleration = forward.scale(.05 * (age < 20 ? .5 : .9) * (caster.health <= 1 ? .5 : 1));
			check(life == 80 && type == DanmakuItems.Bullet.SPARK && color == COLORS[arm], "vortex projectile palette and life");
			check(velocity.distanceTo(sample.expectedVelocity) < 1e-9, "vortex initial velocity");
			return sample;
		}

		@Override
		public void shoot(Entity entity) {
			previewShooter = entity;
		}

		@Override
		public void shoot(SimplifiedProjectile projectile) {
			check(projectile == sample && sample.mover instanceof RectMover, "vortex uses analytic acceleration");
			Vec3 expected = sample.expectedOrigin.add(sample.expectedVelocity.scale(17)).add(sample.expectedAcceleration.scale(17 * 17 / 2.0));
			check(((RectMover) sample.mover).pos(17).distanceTo(expected) < 1e-9, "vortex position after acceleration");
			emissions++;
		}
	}

	private static final class MarisaBullet extends ItemBulletEntity {
		Vec3 expectedOrigin, expectedVelocity, expectedAcceleration;
		MarisaBullet() { super(null, (Level) null); }

		@Override
		public void setPos(double x, double y, double z) {
			check(new Vec3(x, y, z).distanceTo(expectedOrigin) < 1e-9, "vortex spawn position");
		}
	}

	private static final class Host implements SpellRuntimeHost {
		SpellRuntime runtime;
		int timeout = -1;
		boolean failed;
		Host(SpellHealthPlan plan, int level) {
			runtime = new SpellRuntime(plan.rootDefinition(), id -> null, plan);
			runtime.setPermissionLevel(level);
			runtime.enterCurrentPhase(this);
		}
		SpellContext context() { return new SpellContext(this, runtime.getDefinition(), runtime, DifficultyModifiers.DEFAULT); }
		void advance(int ticks) {
			for (int n = 0; n < ticks; n++) runtime.tickCurrentPhase(context(), runtime.getTotalTick());
		}
		@Override public void settleSpellHealthTimeout() { timeout = runtime.getTotalTick(); }
		@Override public void spellHealthTransitionFailed() { failed = true; }
		@Override public LivingEntity self() { return caster; }
		@Override public LivingEntity shooter() { return caster; }
		@Override public LivingEntity owner() { return null; }
		@Override public LivingEntity targetEntity() { return null; }
		@Override public boolean isBossHost() { return false; }
		@Override public SpellRuntime getSpellRuntime() { return runtime; }
		@Override public void setSpellRuntime(SpellRuntime value) { runtime = value; }
		@Override public void clearTemporarySpellCircle() {}
		@Override public void eraseDanmaku(net.minecraft.world.entity.player.Player player) {}
		@Override public void syncSpellState() {}
		@Override public void shoot(dev.xkmc.fastprojectileapi.entity.SimplifiedProjectile projectile) {}
	}
}
