package vibe.liteming.gensokyodanmaku.content.spell.runtime;

import com.mojang.serialization.JsonOps;
import com.electronwill.nightconfig.core.CommentedConfig;
import dev.xkmc.danmakuapi.content.spell.spellcard.CardHolder;
import dev.xkmc.danmakuapi.content.spell.spellcard.SpellCard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.fml.config.IConfigSpec;
import vibe.liteming.gensokyodanmaku.content.spell.shooter.ShooterData;
import vibe.liteming.gensokyodanmaku.content.spell.mover.OwnerOrbitMover;
import vibe.liteming.gensokyodanmaku.init.data.YHModConfig;
import dev.xkmc.danmakuapi.api.DanmakuBullet;
import dev.xkmc.danmakuapi.api.DanmakuLaser;
import dev.xkmc.danmakuapi.content.entity.ItemLaserEntity;
import vibe.liteming.gensokyodanmaku.content.spell.game.MarisaSpell;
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
import vibe.liteming.gensokyodanmaku.content.spell.definition.MoverConfigs.BezierMoverConfig;
import vibe.liteming.gensokyodanmaku.content.spell.definition.MoverConfigs.BezierMoverConfig.BezierSegment;
import vibe.liteming.gensokyodanmaku.content.spell.mover.SplineMover;
import vibe.liteming.gensokyodanmaku.content.spell.mover.TranslateMover;
import vibe.liteming.gensokyodanmaku.content.spell.mover.AttachedFreeRotMover;
import vibe.liteming.gensokyodanmaku.content.spell.mover.AttachedMover;
import dev.xkmc.danmakuapi.content.spell.mover.MoverInfo;
import vibe.liteming.gensokyodanmaku.content.spell.mover.BezierMover;
import vibe.liteming.gensokyodanmaku.content.spell.mover.MultiBezierMover;
import vibe.liteming.gensokyodanmaku.content.spell.mover.OrbitalMover;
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
		var config = CommentedConfig.inMemory();
		YHModConfig.COMMON_SPEC.correct(config);
		var loaded = Class.forName("net.neoforged.fml.config.LoadedConfig").getDeclaredConstructor(
				CommentedConfig.class, java.nio.file.Path.class, net.neoforged.fml.config.ModConfig.class);
		loaded.setAccessible(true);
		YHModConfig.COMMON_SPEC.acceptConfig((IConfigSpec.ILoadedConfig) loaded.newInstance(config, null, null));
		try {
			testMarisaCasts(unsafe);
		} finally {
			YHModConfig.COMMON_SPEC.acceptConfig(null);
		}
		System.out.println("CertificationRuntimeTest passed " + checks + " + proxy, storage and quote tests");
	}

	private static void checkTrackFormulas(Object node) {
		if (node instanceof NumberProvider value) {
			var expression = NumberExprParser.unparse(value);
			verifyTrack(expression != null && value.equals(NumberExprParser.parse(expression)),
					"editor round-trip: " + expression + " from " + value);
		} else if (node instanceof List<?> list) {
			list.forEach(CertificationRuntimeTest::checkTrackFormulas);
		} else if (node instanceof SpellAction && node.getClass().isRecord()) {
			for (var field : node.getClass().getRecordComponents()) {
				try {
					checkTrackFormulas(field.getAccessor().invoke(node));
				} catch (ReflectiveOperationException e) {
					throw new AssertionError(e);
				}
			}
		}
	}

	private static void testCurveMovers() {
		var axis = new Vec3(0, 0, 1);
		var zero = NumberProvider.constant(0);
		var manual = new BezierMoverConfig(List.of(new BezierSegment(5, 3, 0, 10, -3, 0, 15, 0, 0, 40)));
		var saved = MoverConfig.CODEC.encodeStart(JsonOps.INSTANCE, manual).result().orElseThrow();
		verifyTrack(!saved.getAsJsonObject().get("automatic").getAsBoolean()
				&& MoverConfig.CODEC.parse(JsonOps.INSTANCE, saved).result().orElseThrow().equals(manual),
				"manual handles round trip through the unified curve");
		var oldCurve = new BezierMover(Vec3.ZERO, new Vec3(-3, 0, 5), new Vec3(3, 0, 10), new Vec3(0, 0, 15), 40);
		var unified = (MultiBezierMover) manual.create(Vec3.ZERO, axis);
		for (int tick = 0; tick <= 45; tick++)
			verifyTrack(oldCurve.pos(tick).distanceTo(unified.pos(tick)) < 1e-8, "manual path matches single curve " + tick);

		var automatic = new BezierMoverConfig(manual.segments(), true, zero, NumberProvider.constant(2));
		var json = MoverConfig.CODEC.encodeStart(JsonOps.INSTANCE, automatic).result().orElseThrow();
		var decoded = MoverConfig.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow();
		var arc = (MultiBezierMover) decoded.create(Vec3.ZERO, axis);
		verifyTrack(arc.pos(20).distanceTo(new Vec3(0, 2, 7.5)) < 1e-8, "single curve bends at its midpoint");
		var joined = automatic.withSegments(List.of(new BezierSegment(1, 2, 3, 4, 5, 6, 6, 0, 2, 10),
				new BezierSegment(1, 2, 3, 4, 5, 6, 9, 0, -2, 30)));
		var sibling = new MoverConfigs.ZeroMoverConfig();
		var layers = new MoverConfigs.LayeredMoverConfig(List.of(sibling, manual));
		var timed = new MoverConfigs.CompositeMoverConfig(List.of(new MoverConfigs.CompositeMoverConfig.Segment(75, layers)));
		var fixed = new MoverConfigs.FacingConfig(timed, zero);
		var changed = fixed.withChild(0, fixed.childAt(0).withChild(1, joined));
		var nested = MoverConfig.CODEC.encodeStart(JsonOps.INSTANCE, changed).result().orElseThrow();
		verifyTrack(MoverConfig.CODEC.parse(JsonOps.INSTANCE, nested).result().orElseThrow().equals(changed)
				&& changed instanceof MoverConfigs.FacingConfig facing && facing.rate().equals(zero)
				&& changed.childAt(0).childAt(1).equals(joined)
				&& changed.childAt(0).childAt(0).equals(sibling)
				&& fixed.childAt(0).childAt(1).equals(manual)
				&& ((MoverConfigs.CompositeMoverConfig) changed.motion()).segments().get(0).duration()
						.equals(timed.segments().get(0).duration()), "nested edits preserve facing, siblings and duration");
		var path = (MultiBezierMover) joined.create(Vec3.ZERO, axis);
		verifyTrack(path.pos(10).distanceTo(new Vec3(0, 2, 6)) < 1e-8
				&& path.pos(40).distanceTo(new Vec3(0, 0, 15)) < 1e-8, "segments use relative endpoints");
		double dt = 0.00001;
		var entering = path.pos(10).subtract(path.pos(10 - dt)).scale(1 / dt);
		var leaving = path.pos(10 + dt).subtract(path.pos(10)).scale(1 / dt);
		verifyTrack(entering.distanceTo(leaving) < 1e-5, "unequal durations have continuous join velocity");
		var pause = joined.withSegments(List.of(joined.segments().get(0), new BezierSegment(1, 2, 3, 4, 5, 6, 0, 0, 0, 10)));
		var stopped = (MultiBezierMover) pause.create(Vec3.ZERO, axis);
		verifyTrack(stopped.pos(15).distanceTo(stopped.pos(10)) < 1e-8, "repeated waypoint holds position");
		var spiral = (OrbitalMover) MoverConfigs.OrbitalMoverConfig.spiral()
				.create(Vec3.ZERO, axis, axis);
		verifyTrack(spiral.pos(30).distanceTo(new Vec3(0, 1.2, 9)) < 1e-8
				&& spiral.pos(60).distanceTo(new Vec3(0, 2.4, 18)) < 1e-8, "forward expanding spiral");
	}

	private static MoverConfig decodePath(String data) {
		var parsed = MoverConfig.CODEC.parse(JsonOps.INSTANCE, com.google.gson.JsonParser.parseString(data)).result().orElseThrow();
		var encoded = MoverConfig.CODEC.encodeStart(JsonOps.INSTANCE, parsed).result().orElseThrow();
		return MoverConfig.CODEC.parse(JsonOps.INSTANCE, encoded).result().orElseThrow();
	}

	private static void testMotionControls() {
		var forward = new Vec3(0, 0, 1);
		var east = new Vec3(1, 0, 0);
		var up = new Vec3(0, 1, 0);
		var line = new SplineMover(List.of(Vec3.ZERO, east.scale(10)), 20, false);
		for (int tick = 0; tick <= 25; tick++)
			verifyTrack(line.pos(tick).distanceTo(east.scale(tick * .5)) < 1e-9, "uniform open spline " + tick);
		var uneven = new SplineMover(List.of(Vec3.ZERO, east.scale(3), east.scale(10), east.scale(10)), 20, false);
		verifyTrack(Math.abs(uneven.pos(10).x - 5) < .02 && Math.abs(uneven.pos(22).x - 11) < .01,
				"unequal spline spans use distance and duplicate endpoints preserve exit velocity");
		var loop = new SplineMover(List.of(Vec3.ZERO, up, east, Vec3.ZERO), 30, true);
		verifyTrack(loop.pos(37).distanceTo(loop.pos(7)) < 1e-8, "closed spline wraps");
		for (var invalid : List.of("{\"type\":\"bezier\",\"segments\":[]}",
				"{\"type\":\"spline\",\"waypoints\":[[0,0,0]]}", "{\"type\":\"unknown_path\"}")) {
			var json = com.google.gson.JsonParser.parseString(invalid);
			verifyTrack(MoverConfig.CODEC.parse(JsonOps.INSTANCE, json).result().isEmpty(), "reject invalid path " + invalid);
		}

		var horizontal = (OrbitalMover) decodePath("""
				{"type":"orbital","plane":"horizontal","initial_angle":90,"radius":2,"radial_accel":1,
				 "drift":"tick * 0.1","axial_speed":0.2}
				""").create(Vec3.ZERO, forward);
		verifyTrack(horizontal.pos(2).distanceTo(new Vec3(-4, .6, 0)) < 1e-8, "horizontal radius and additive drift");
		var launch = (OrbitalMover) decodePath("""
				{"type":"orbital","plane":"launch","angular_accel":45,"radius":1,"axial_speed":1}
				""").create(Vec3.ZERO, up);
		verifyTrack(launch.pos(2).distanceTo(new Vec3(2, 0, -1)) < 1e-8, "vertical launch plane");
		for (String space : List.of("local", "base", "world")) {
			var formula = (TranslateMover) decodePath("""
					{"type":"formula","space":"%s","x":"tick","y":"1","z":"0","aim":"forward","speed":0.5}
					""".formatted(space)).create(Vec3.ZERO, east, forward);
			var expected = switch (space) {
				case "local" -> new Vec3(4, 0, 3);
				case "base" -> new Vec3(-1, 0, 6);
				default -> new Vec3(4, 1, 2);
			};
			verifyTrack(formula.pos(4).distanceTo(expected) < 1e-8, "offset frame independent of drift " + space);
		}
		var fixed = (TranslateMover) decodePath("""
				{"type":"formula","x":"3","y":"4","aim":"fixed","speed":0.5}
				""").create(Vec3.ZERO, forward);
		verifyTrack(fixed.pos(10).distanceTo(new Vec3(3, 4, 0)) < 1e-8, "fixed direction normalized");
		for (boolean follow : List.of(false, true)) {
			var attached = decodePath("{\"type\":\"attached\",\"follow_facing\":" + follow + "}").create(Vec3.ZERO, forward);
			verifyTrack(follow ? attached instanceof AttachedFreeRotMover : attached instanceof AttachedMover, "attached facing");
		}
		var nested = decodePath("""
				{"type":"layered","layers":[{"type":"composite","segments":[
				  {"duration":5,"mover":{"type":"formula","x":"tick","facing_rate":0}},
				  {"duration":5,"mover":{"type":"formula","y":"tick","facing_rate":90}}]}]}
				""").create(Vec3.ZERO, forward);
		var step = nested.move(new MoverInfo(6, east.scale(5), east, null));
		verifyTrack(step.vec().distanceTo(up) < 1e-8 && step.rot().distanceTo(
				dev.xkmc.fastprojectileapi.entity.ProjectileMovement.of(east.scale(-1)).rot()) < 1e-6,
				"layered sequence keeps distance and turns using segment time");
		var trace = decodePath("""
				{"type":"tracing","speed":1,"turn_rate":30,"delay":2,"retarget":false,"offset_space":"target_facing"}
				""").create(Vec3.ZERO, forward, forward, east.scale(20), Vec3.ZERO);
		verifyTrack(trace.move(new MoverInfo(2, Vec3.ZERO, forward, null)).vec().distanceTo(forward) < 1e-8
				&& Math.abs(trace.move(new MoverInfo(3, Vec3.ZERO, forward, null)).vec().x - .5) < 1e-7,
				"steering respects delay and turn rate");

		String raw = """
				{"id":"test:curves","display":{"name":"Curves"},"entry_phase":"test:main","phases":{"test:main":{
				"id":"test:main","on_tick":[{"type":"fire_danmaku","bullet":"ball","color":"red","count":1,
				"speed":0.4,"lifetime":60,"mover":{"type":"layered","layers":[
				  {"type":"orbital","plane":"cross","angular_speed":12,"radial_speed":0.04,"axial_speed":0.3},
				  {"type":"bezier","automatic":true,"segments":[{"end_forward":15,"duration":40}],"bend_up":2}
				]}}]}}}
				""";
		var diagnostic = vibe.liteming.gensokyodanmaku.content.spell.definition.SpellJsonChecker.check(raw);
		verifyTrack(diagnostic.clean(), "explicit mover defaults " + diagnostic.feedback());
		verifyTrack(!vibe.liteming.gensokyodanmaku.content.spell.definition.SpellJsonChecker.check(raw.replace("bend_up", "bend_typo")).clean(),
				"typos remain visible");
		for (var card : List.of(MigratedSpellCards.doremi(), MigratedSpellCards.yukari())) {
			var json = SpellDefinition.CODEC.encodeStart(JsonOps.INSTANCE, card).result().orElseThrow();
			var restored = SpellDefinition.CODEC.parse(JsonOps.INSTANCE, json).result().orElseThrow();
			verifyTrack(SpellHash.canonicalHash(card).equals(SpellHash.canonicalHash(restored)), "built-in path " + card.id);
		}
	}

	private static void testTrackContract(SpellDefinition definition) {
		testCurveMovers();
		testMotionControls();
		for (String name : vibe.liteming.gensokyodanmaku.content.spell.template.SpellTemplates.names()) {
			var template = vibe.liteming.gensokyodanmaku.content.spell.template.SpellTemplates.create(definition.id, name);
			verifyTrack(SpellHash.canonicalHash(template).length() == 64, "template re-encodes: " + name);
		}
		checkTrackFormulas(definition.getPhase(definition.entryPhase).onTick);
		var oldJson = com.google.gson.JsonParser.parseString("{\"type\":\"marisa_pattern\",\"pattern\":\"advance\"}");
		verifyTrack(SpellAction.CODEC.parse(JsonOps.INSTANCE, oldJson).result().orElseThrow().equals(MarisaPatternAction.ADVANCE),
				"legacy pattern action remains readable");
		var limits = SpellAnalysisLimits.certificationDefaults();
		verifyTrack(SpellHash.canonicalHash(definition).length() == 64, "stable Codec and canonical hash");
		verifyTrack(SpellAnalyzer.analyzePreview(definition, limits).maxSpawnPerTick() >= 20, "projection sees nested emission");
		for (var expression : List.of("if_le($health_fraction, 0.05, 0.5, 1)", "if_lt($track_tick, 40, 0.1, 0.8)",
				"sin_rad((($track_tick * 0.1) + $arm), 0.15)", "$mirror_speed", "gaussian(0, 10)")) {
			var value = NumberExprParser.parse(expression);
			verifyTrack(value != null && value.equals(NumberExprParser.parse(NumberExprParser.unparse(value))), "expression " + expression);
		}
		var id = definition.entryPhase;
		var vortex = definition.getPhase(id).onTick.stream().filter(TrackActions.Track.class::isInstance)
				.map(TrackActions.Track.class::cast).filter(t -> t.name().equals("black_hole")).findFirst().orElseThrow();
		var one = NumberProvider.constant(1);
		var start = new TrackActions.Start(vortex.name(), one, one);
		var phase = new PhaseDefinition(id, List.of(), List.of(start, start, vortex), List.of(), List.of(), List.of());
		var reusable = new SpellDefinition(definition.id, definition.display, definition.itemForm, id,
				java.util.Map.of(id, phase), definition.difficulty);
		var analysis = SpellAnalyzer.analyze(reusable, SpellAnalysisProfile.CERTIFICATION, limits,
				java.util.Set.of(SpellCapability.EXPERIMENTAL_FIRE));
		verifyTrack(analysis.maxSpawnPerTick() == 20 && analysis.totalSpawnUpperBound() == 20L * limits.certificationWindowTicks(),
				"same-name starts share one bounded body for player casts");
		var zero = NumberProvider.constant(0);
		var arm = (SpellActions.RepeatAction) vortex.body().get(3);
		var pair = (SpellActions.RepeatAction) arm.body().get(0);
		var ray = (SpellActions.RepeatAction) pair.body().get(2);
		var shot = (FireDanmakuAction) ray.body().get(1);
		verifyTrack(shot.launchVectors().orElseThrow().equals(new FireDanmakuAction.LaunchVectors("pos", "vel"))
				&& shot.mover().orElseThrow() instanceof MoverConfigs.AccelerationConfig acceleration
				&& acceleration.vector().orElseThrow().equals("acc"), "vortex uses standard bullet + acceleration");
		var edited = shot.withLifetime(one).withRandomAxis(false).withYsmProjectile(java.util.Optional.empty())
				.withMover(java.util.Optional.of(new MoverConfigs.FacingConfig(new MoverConfigs.ZeroMoverConfig(), one)));
		var editedJson = SpellAction.CODEC.encodeStart(JsonOps.INSTANCE, edited).result().orElseThrow();
		var restored = (FireDanmakuAction) SpellAction.CODEC.parse(JsonOps.INSTANCE, editedJson).result().orElseThrow();
		verifyTrack(restored.launchVectors().equals(shot.launchVectors())
				&& restored.mover().orElseThrow() instanceof MoverConfigs.FacingConfig, "ordinary edits and mover swaps retain vector launch");
		var ordinary = shot.withLaunchVectors(java.util.Optional.empty()).withMover(java.util.Optional.empty());
		verifyTrack(!SpellAction.CODEC.encodeStart(JsonOps.INSTANCE, ordinary).result().orElseThrow()
				.getAsJsonObject().has("launch_vectors"), "ordinary bullets omit optional vector data");
		verifyTrack(vibe.liteming.gensokyodanmaku.content.spell.certification.SpellColorExtractor.extract(reusable) != null,
				"certification reads indexed spiral palette");
		var hiddenOrigin = new vibe.liteming.gensokyodanmaku.content.spell.definition.OriginConfig(
				vibe.liteming.gensokyodanmaku.content.spell.definition.OriginConfig.OriginMode.TARGET, zero, zero, zero, zero);
		verifyTrack(!vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter.capabilities(shot.withOrigin(hiddenOrigin))
				.contains(SpellCapability.ORIGIN_TARGET), "inactive pattern origin does not require target permission");
		var triple = restored.withLaunchVectors(java.util.Optional.of(new FireDanmakuAction.LaunchVectors("center", "forward")))
				.withCount(NumberProvider.constant(3)).withSpeed(NumberProvider.constant(2))
				.withOrigin(hiddenOrigin).withOuterCount(java.util.Optional.of(NumberProvider.constant(12)));
		var triplePhase = new PhaseDefinition(id, List.of(), List.of(start, vortex.withBody(List.of(triple))),
				List.of(), List.of(), List.of());
		var tripleCard = new SpellDefinition(definition.id, definition.display, definition.itemForm, id,
				java.util.Map.of(id, triplePhase), definition.difficulty);
		verifyTrack(SpellAnalyzer.analyze(tripleCard, SpellAnalysisProfile.CERTIFICATION, limits,
				java.util.Set.of(SpellCapability.EXPERIMENTAL_FIRE)).maxSpawnPerTick() == 3,
				"track launches count shots once, independent of inactive pattern settings");
		var coord = new vibe.liteming.gensokyodanmaku.content.spell.definition.NumberProviders.TargetX();
		var curve = new BezierMoverConfig(List.of(new BezierSegment(coord, zero, zero, zero, zero, zero,
				one, zero, zero, one)), true, zero, zero);
		for (var active : List.of(curve, new BezierMoverConfig(curve.segments()),
				new BezierMoverConfig(curve.segments(), true, coord, zero))) {
			var caps = vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter.capabilities(
					shot.withMover(java.util.Optional.of(active)));
			verifyTrack(caps.contains(SpellCapability.TARGET_COORDINATE) == (active != curve),
					"only active curve controls require target coordinate permission");
		}
		var tracking = decodePath("""
				{"type":"composite","facing_rate":0,"segments":[{"duration":12,"mover":
				  {"type":"tracing","speed":0.5,"offset_x":"tx - ox"}}]}
				""");
		var trackingCaps = vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter.capabilities(
				ordinary.withMover(java.util.Optional.of(tracking)));
		verifyTrack(trackingCaps.containsAll(List.of(SpellCapability.TRACKING_MOVER, SpellCapability.TARGET_COORDINATE)),
				"inline facing preserves tracking and target permissions");
		for (String term : List.of("dx", "ty", "targetZ", "dist", "$dx", "tick")) {
			var formula = MoverConfigs.FormulaMoverConfig.local(term, "0", "0", 0);
			var caps = vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter.capabilities(ordinary.withMover(java.util.Optional.of(formula)));
			verifyTrack(caps.contains(SpellCapability.TARGET_COORDINATE) == !List.of("$dx", "tick").contains(term),
					"only active target terms require coordinate permission: " + term);
		}
		var targetShot = shot.withLaunchVectors(java.util.Optional.of(new FireDanmakuAction.LaunchVectors("target", "forward")))
				.withMover(java.util.Optional.of(new MoverConfigs.FacingConfig(
						new MoverConfigs.AccelerationConfig(zero, zero, zero).withVector("target"), zero)));
		var permissions = vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter.capabilities(targetShot);
		verifyTrack(permissions.containsAll(List.of(SpellCapability.EXPERIMENTAL_FIRE, SpellCapability.ORIGIN_TARGET,
				SpellCapability.TARGET_COORDINATE)), "origin and nested mover respect target permissions");
		var timed = new TrackActions.Laser("yellow", TrackActions.Selection.INDEX, zero, one, one,
				"center", "target", TrackActions.Attachment.NONE, NumberProvider.constant(199), one, one, one);
		var capabilities = vibe.liteming.gensokyodanmaku.content.spell.analysis.SpecialNodeCounter.capabilities(timed);
		verifyTrack(capabilities.contains(SpellCapability.LONG_LIFETIME) && capabilities.contains(SpellCapability.TARGET_COORDINATE),
				"timing segments and vector direction are subject to permission checks");
		for (var bad : List.of(List.<SpellAction>of(start), List.<SpellAction>of(vortex, vortex),
				List.<SpellAction>of(start, vortex.withBody(List.of(edited))), // pos and vel are undefined here
				List.<SpellAction>of(edited), List.<SpellAction>of(targetShot.withLaunchVectors(java.util.Optional.empty())),
				List.<SpellAction>of(new TrackActions.End()), List.<SpellAction>of(new SpellActions.SequenceAction(List.of(vortex))))) {
			var invalid = new PhaseDefinition(id, List.of(), bad, List.of(), List.of(), List.of());
			try {
				SpellAnalyzer.analyzePreview(new SpellDefinition(definition.id, definition.display, definition.itemForm,
						id, java.util.Map.of(id, invalid), definition.difficulty), limits);
				throw new AssertionError("invalid track layout accepted");
			} catch (SpellAnalysisException expected) {
				verifyTrack(expected.getMessage().toLowerCase(java.util.Locale.ROOT).contains("track"), "invalid track layout diagnosed");
			}
		}
		var counter = vortex.withBody(List.of(new SpellActions.AddVariable("count", 1)));
		var trialPhase = new PhaseDefinition(id, List.of(), List.of(start, start, counter), List.of(), List.of(), List.of());
		var trial = new Host(new SpellDefinition(definition.id, definition.display, definition.itemForm, id,
				Map.of(id, trialPhase), definition.difficulty));
		trial.advance(3);
		var frames = trial.runtime.saveToTag().getList("ActionTracks", 10);
		verifyTrack(frames.size() == 1 && frames.getCompound(0).getCompound("Values").getDouble("count") == 2
				&& trial.runtime.getVariable("count") == 0, "ordinary non-driver trial runs one isolated track");
		var forbidden = new SpellActions.DisabledAction(vortex.withBody(List.of(new TrackActions.Velocity("aim", one))));
		var disabled = new PhaseDefinition(id, List.of(), List.of(forbidden), List.of(), List.of(), List.of());
		try {
			SpellAnalyzer.analyze(new SpellDefinition(definition.id, definition.display, definition.itemForm, id,
					java.util.Map.of(id, disabled), definition.difficulty), SpellAnalysisProfile.MARKET);
			throw new AssertionError("market admitted hidden movement");
		} catch (SpellAnalysisException expected) {
			verifyTrack(expected.getMessage().contains("set_velocity"), "market walks disabled track bodies");
		}
	}

	private static void verifyTrack(boolean yes, String description) {
		check(yes, description);
	}

	private static void testMarisaVortex(Unsafe unsafe) throws Exception {
		var original = MigratedSpellCards.marisa();
		var encoded = SpellDefinition.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
		check(encoded.toString().contains("\"fire_danmaku\"") && encoded.toString().contains("\"launch_vectors\"")
				&& !encoded.toString().contains("vector_bullet") && !encoded.toString().contains("marisa_pattern") && !encoded.toString().contains("legacy_ticker"),
				"Marisa exports only general action nodes");
		var definition = SpellDefinition.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		check(SpellJsonChecker.check(encoded.toString()).clean(), "editor accepts the encoded Marisa definition");
		testTrackContract(definition);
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
			if (age == 39) {
				var saved = runtime.saveToTag();
				check(saved.contains("ActionTracks"), "in-flight vortex is saved");
				runtime = new SpellRuntime(definition);
				runtime.loadFromTag(saved);
				ctx = new SpellContext(preview, definition, runtime, DifficultyModifiers.DEFAULT);
			}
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
		Vec3 movement;
		@Override public void setDeltaMovement(Vec3 value) { movement = value; }
		@Override public Vec3 getDeltaMovement() { return movement == null ? Vec3.ZERO : movement; }
		@Override public double getAttributeValue(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) { return 20; }
	}

	private static void testMarisaCasts(Unsafe unsafe) throws Exception {
		var definition = MigratedSpellCards.marisa();
		caster.world = (CastLevel) unsafe.allocateInstance(CastLevel.class);
		var legacyOrbit = MarisaSpell.MirrorOrbitMover.class.getDeclaredMethod("at", Vec3.class, int.class);
		legacyOrbit.setAccessible(true);
		for (String name : List.of("dash_star", "earth_light", "master_spark", "double", "ultimate")) {
			boolean earth = name.equals("earth_light");
			boolean mirror = name.equals("double");
			boolean dash = name.equals("dash_star");
			boolean ultimate = name.equals("ultimate");
			caster.health = ultimate ? 2 : mirror ? 8 : 20;
			var old = CastPreview.create(unsafe);
			var now = CastPreview.create(unsafe);
			var rush = new MarisaSpell.DashStarSpell(old.forward());
			var cycles = MarisaSpell.DashStarSpell.class.getDeclaredField("maxDashCount");
			cycles.setAccessible(true);
			cycles.setInt(rush, 2);
			var spark = new MarisaSpell.MasterSpark(old.forward());
			var light = new MarisaSpell.EarthLight();
			var runtime = new SpellRuntime(definition);
			runtime.setVariable("cooldown", 1000);
			runtime.setVariable("entered_final", 1);
			var count = NumberProvider.constant(dash ? 2 : 1);
			var ctx = new SpellContext(now, definition, runtime, DifficultyModifiers.DEFAULT);
			new TrackActions.Start(dash || earth ? name : "master_spark", count, count).execute(ctx);
			for (int tick = 0; tick < (dash ? 82 : ultimate ? 151 : 101); tick++) {
				old.aim = now.aim = new Vec3(11 + tick * .12, 3, 9 - tick * .07);
				if (dash) rush.tick(old, null);
				else if (earth) light.tick(old, null);
				else spark.tick(old, null);
				var movement = caster.getDeltaMovement();
				old.origin = old.origin.add(movement);
				runtime.tickCurrentPhase(ctx, tick);
				check(old.origin.equals(now.origin) && old.events.equals(now.events), name + " exact output at tick " + tick);
				if (mirror) {
					var expected = (Vec3) legacyOrbit.invoke(old.satellite.mover, old.origin, tick + 1);
					var actual = ((OwnerOrbitMover) now.satellite.mover).at(now.origin, tick + 1);
					check(expected.equals(actual) && old.satellite.getXRot() == now.satellite.getXRot()
							&& old.satellite.getYRot() == now.satellite.getYRot()
							&& old.satellite.retired == now.satellite.retired && now.satellite.retired == (tick == 100),
							"mirror position, independent aim and retirement " + tick);
					old.satellite.pos = expected;
					now.satellite.pos = actual;
				}
				old.events.clear();
				now.events.clear();
			}
			check(!runtime.saveToTag().contains("ActionTracks"), name + " completes");
		}
		caster.health = 20;
	}

	private static final class CastPreview extends PreviewCardHolder {
		Vec3 origin, aim;
		RandomSource random;
		List<Object> events;
		ItemLaserEntity laser;
		CastBullet bullet;
		CastMirror satellite;

		CastPreview() { super(null); }
		static CastPreview create(Unsafe unsafe) throws Exception {
			var holder = (CastPreview) unsafe.allocateInstance(CastPreview.class);
			holder.random = RandomSource.create(1205);
			holder.origin = new Vec3(2, 15, 8);
			holder.aim = new Vec3(13, 9, -12);
			holder.events = new java.util.ArrayList<>();
			holder.laser = (ItemLaserEntity) unsafe.allocateInstance(ItemLaserEntity.class);
			holder.bullet = (CastBullet) unsafe.allocateInstance(CastBullet.class);
			holder.satellite = (CastMirror) unsafe.allocateInstance(CastMirror.class);
			holder.satellite.root = holder;
			holder.satellite.setUUID(UUID.randomUUID());
			holder.satellite.rng = RandomSource.create(541);
			var dimensions = Entity.class.getDeclaredField("dimensions");
			dimensions.setAccessible(true);
			dimensions.set(holder.satellite, net.minecraft.world.entity.EntityDimensions.fixed(1, 1));
			return holder;
		}

		@Override public LivingEntity self() { return caster; }
		@Override public Vec3 center() { return origin; }
		@Override public Vec3 target() { return aim; }
		@Override public Vec3 forward() { return aim.subtract(origin).normalize(); }
		@Override public void setCasterCenter(Vec3 center) { origin = center; }
		@Override public RandomSource random() { return random; }
		@Override public int beginPreviewAction(SpellAction action) { return -1; }

		@Override public ItemBulletEntity prepareDanmaku(int life, Vec3 velocity, DanmakuBullet type, DyeColor color) {
			events.add(List.of(life, velocity, type, color));
			return bullet;
		}

		@Override public ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 dir, float length, DanmakuLaser type, DyeColor color) {
			events.add(List.of(life, pos, dir, length, type, color));
			return laser;
		}

		@Override public void shoot(SimplifiedProjectile projectile) {
			events.add(projectile == bullet ? bullet.spawn : laser.mover == null ? "fixed" : laser.mover.getClass());
		}

		@Override public ShooterEntity prepareShooter(ShooterData data, SpellCard spell) { return satellite; }
		@Override public void shoot(ShooterEntity shooter) { events.add(satellite.pos); }
	}

	private static final class CastLevel extends ServerLevel {
		CastLevel() { super(null, null, null, null, null, null, null, false, 0, null, false, null); }
		@Override public boolean isPositionEntityTicking(BlockPos pos) { return true; }
		@Override public BlockPos getHeightmapPos(Heightmap.Types type, BlockPos pos) {
			return pos.below(Math.floorMod(pos.getX(), 30));
		}
	}

	private static final class CastMirror extends ShooterEntity {
		CastPreview root;
		RandomSource rng;
		Vec3 pos;
		boolean retired;
		CastMirror() { super(null, null); }
		@Override public Level level() { return caster.world; }
		@Override public Vec3 center() { return pos.add(0, .5, 0); }
		@Override public RandomSource getRandom() { return rng; }
		@Override public void setInvulnerable(boolean value) {}
		@Override public void inheritDamageFrom(CardHolder holder) {}
		@Override public void setPos(double x, double y, double z) { pos = new Vec3(x, y, z); }
		@Override public void remove(RemovalReason reason) { retired = true; }
		@Override public ItemBulletEntity prepareDanmaku(int life, Vec3 velocity, DanmakuBullet type, DyeColor color) {
			return root.prepareDanmaku(life, velocity, type, color);
		}
		@Override public ItemLaserEntity prepareLaser(int life, Vec3 pos, Vec3 dir, float length, DanmakuLaser type, DyeColor color) {
			return root.prepareLaser(life, pos, dir, length, type, color);
		}
		@Override public void shoot(SimplifiedProjectile projectile) {
			root.events.add("satellite warning");
		}
	}

	private static final class CastBullet extends ItemBulletEntity {
		Vec3 spawn;
		CastBullet() { super(null, (Level) null); }
		@Override public void setPos(double x, double y, double z) { spawn = new Vec3(x, y, z); }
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
		Host(SpellDefinition definition) { runtime = new SpellRuntime(definition); }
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
