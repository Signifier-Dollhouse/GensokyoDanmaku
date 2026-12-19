package vibe.liteming.gensokyodanmaku.init.data;

import vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellAnalysisLimits;
import vibe.liteming.gensokyodanmaku.content.spell.definition.SpellTitleStyle.GradientDirection;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.config.ModConfig;
import org.apache.commons.lang3.tuple.Pair;

public class YHModConfig {

	public static class Client {

		public final ModConfigSpec.BooleanValue laserRenderAdditive;
		public final ModConfigSpec.BooleanValue laserRenderInverted;
		public final ModConfigSpec.DoubleValue laserTransparency;
		public final ModConfigSpec.BooleanValue adaptiveProjectileMesh;
		public final ModConfigSpec.IntValue giantSphereBaseSegments;
		public final ModConfigSpec.IntValue giantSphereBaseRings;
		public final ModConfigSpec.IntValue laserCylinderBaseSegments;
		public final ModConfigSpec.DoubleValue farDanmakuFading;
		public final ModConfigSpec.DoubleValue selfDanmakuFading;
		public final ModConfigSpec.DoubleValue fadingStart;
		public final ModConfigSpec.DoubleValue fadingEnd;
		public final ModConfigSpec.IntValue powerInfoXAnchor;
		public final ModConfigSpec.IntValue powerInfoXOffset;
		public final ModConfigSpec.IntValue powerInfoYAnchor;
		public final ModConfigSpec.IntValue powerInfoYOffset;
		public final ModConfigSpec.BooleanValue activeSpellHudEnabled;
		public final ModConfigSpec.IntValue activeSpellHudXAnchor;
		public final ModConfigSpec.IntValue activeSpellHudXOffset;
		public final ModConfigSpec.IntValue activeSpellHudYAnchor;
		public final ModConfigSpec.IntValue activeSpellHudYOffset;
		public final ModConfigSpec.DoubleValue activeSpellHudScale;
		public final ModConfigSpec.DoubleValue spellTitleScale;
		public final ModConfigSpec.DoubleValue spellTitleDockStart;
		public final ModConfigSpec.DoubleValue spellTitleBackgroundScale;
		public final ModConfigSpec.DoubleValue spellTitleBackgroundX;
		public final ModConfigSpec.DoubleValue spellTitleBackgroundY;
		public final ModConfigSpec.IntValue spellTitleGradientStart;
		public final ModConfigSpec.IntValue spellTitleGradientEnd;
		public final ModConfigSpec.EnumValue<GradientDirection> spellTitleGradientDirection;
		public final ModConfigSpec.BooleanValue combatStatusHudEnabled;
		public final ModConfigSpec.IntValue combatStatusHudXAnchor;
		public final ModConfigSpec.IntValue combatStatusHudXOffset;
		public final ModConfigSpec.IntValue combatStatusHudYAnchor;
		public final ModConfigSpec.IntValue combatStatusHudYOffset;
		public final ModConfigSpec.DoubleValue combatStatusHudScale;
		public final ModConfigSpec.BooleanValue spellCardTotemAnimation;
		public final ModConfigSpec.BooleanValue feedbackCameraShakeEnabled;
		public final ModConfigSpec.DoubleValue feedbackCameraShakeScale;
		public final ModConfigSpec.ConfigValue<String> classicControlForwardKey;
		public final ModConfigSpec.ConfigValue<String> classicControlBackwardKey;
		public final ModConfigSpec.ConfigValue<String> classicControlLeftKey;
		public final ModConfigSpec.ConfigValue<String> classicControlRightKey;
		public final ModConfigSpec.ConfigValue<String> classicControlAscendKey;
		public final ModConfigSpec.ConfigValue<String> classicControlDescendKey;
		public final ModConfigSpec.ConfigValue<String> classicControlFocusKey;
		public final ModConfigSpec.ConfigValue<String> classicControlToggleKey;
		public final ModConfigSpec.ConfigValue<String> classicControlNonSpellKey;
		public final ModConfigSpec.ConfigValue<String> classicControlNextSpellKey;
		public final ModConfigSpec.ConfigValue<String> danmakuCombatModifierKey;
		public final ModConfigSpec.ConfigValue<String> danmakuCombatToggleKey;
		public final ModConfigSpec.ConfigValue<String> autoDodgePilotControlKey;
		public final ModConfigSpec.DoubleValue classicControlLowSpeedMultiplier;
		public final ModConfigSpec.DoubleValue previewBlockTargetX;
		public final ModConfigSpec.DoubleValue previewBlockTargetY;
		public final ModConfigSpec.DoubleValue previewBlockTargetZ;
		public final ModConfigSpec.DoubleValue previewBlockTargetWidth;
		public final ModConfigSpec.DoubleValue previewBlockTargetHeight;
		public final ModConfigSpec.DoubleValue previewBlockTargetDepth;

		Client(ModConfigSpec.Builder builder) {
			laserRenderAdditive = builder.comment("Whether laser rendering uses additive blending (brighter)")
					.translation("config.youkaishomecoming.client.laserRenderAdditive")
					.define("laserRenderAdditive", true);
			laserRenderInverted = builder.comment("Whether to invert the laser rendering blend mode")
					.translation("config.youkaishomecoming.client.laserRenderInverted")
					.define("laserRenderInverted", true);
			laserTransparency = builder.comment("Transparency of laser rendering.")
					.translation("config.youkaishomecoming.client.laserTransparency")
					.defineInRange("laserTransparency", 0.5, 0, 1);
			adaptiveProjectileMesh = builder.comment("Adapt giant sphere and cylinder laser mesh detail to projectile visual size.")
					.translation("config.youkaishomecoming.client.adaptiveProjectileMesh")
					.define("adaptiveProjectileMesh", true);
			giantSphereBaseSegments = builder.comment("Base longitude segments for giant sphere danmaku when adaptive mesh is enabled.")
					.translation("config.youkaishomecoming.client.giantSphereBaseSegments")
					.defineInRange("giantSphereBaseSegments", 16, 8, 32);
			giantSphereBaseRings = builder.comment("Base latitude rings for giant sphere danmaku when adaptive mesh is enabled.")
					.translation("config.youkaishomecoming.client.giantSphereBaseRings")
					.defineInRange("giantSphereBaseRings", 8, 4, 16);
			laserCylinderBaseSegments = builder.comment("Base side count for cylindrical laser rendering when adaptive mesh is enabled.")
					.translation("config.youkaishomecoming.client.laserCylinderBaseSegments")
					.defineInRange("laserCylinderBaseSegments", 12, 4, 24);
			farDanmakuFading = builder.comment("Fade factor for distant danmaku.")
					.translation("config.youkaishomecoming.client.farDanmakuFading")
					.defineInRange("farDanmakuFading", 0.5d, 0, 1);
			selfDanmakuFading = builder.comment("Fade factor for self danmaku.")
					.translation("config.youkaishomecoming.client.selfDanmakuFading")
					.defineInRange("selfDanmakuFading", 0.5d, 0, 1);
			fadingStart = builder.comment("Distance where distant danmaku fading begins.")
					.translation("config.youkaishomecoming.client.fadingStart")
					.defineInRange("fadingStart", 8d, 0, 128);
			fadingEnd = builder.comment("Distance where distant danmaku fading completes.")
					.translation("config.youkaishomecoming.client.fadingEnd")
					.defineInRange("fadingEnd", 64d, 0, 128);
			powerInfoXAnchor = builder.comment("Horizontal anchor of the power info overlay.")
					.translation("config.youkaishomecoming.client.powerInfoXAnchor")
					.defineInRange("powerInfoXAnchor", 1, -1, 1);
			powerInfoXOffset = builder.comment("Horizontal offset of the power info overlay.")
					.translation("config.youkaishomecoming.client.powerInfoXOffset")
					.defineInRange("powerInfoXOffset", -8, -1000, 1000);
			powerInfoYAnchor = builder.comment("Vertical anchor of the power info overlay.")
					.translation("config.youkaishomecoming.client.powerInfoYAnchor")
					.defineInRange("powerInfoYAnchor", 0, -1, 1);
			powerInfoYOffset = builder.comment("Vertical offset of the power info overlay.")
					.translation("config.youkaishomecoming.client.powerInfoYOffset")
					.defineInRange("powerInfoYOffset", 0, -1000, 1000);

			builder.translation("config.youkaishomecoming.client.hud").push("hud");
			{
				builder.translation("config.youkaishomecoming.client.hud.active_spell").push("active_spell");
				{
					activeSpellHudEnabled = builder.comment("Show active spell card names on the HUD.")
							.translation("config.youkaishomecoming.client.hud.active_spell.enabled")
							.define("enabled", true);
					activeSpellHudXAnchor = builder.comment("Horizontal anchor: -1 left, 0 center, 1 right.")
							.translation("config.youkaishomecoming.client.hud.active_spell.xAnchor")
							.defineInRange("xAnchor", 1, -1, 1);
					activeSpellHudXOffset = builder.comment("Horizontal pixel offset from the anchor.")
							.translation("config.youkaishomecoming.client.hud.active_spell.xOffset")
							.defineInRange("xOffset", -8, -2000, 2000);
					activeSpellHudYAnchor = builder.comment("Vertical anchor: -1 top, 0 center, 1 bottom.")
							.translation("config.youkaishomecoming.client.hud.active_spell.yAnchor")
							.defineInRange("yAnchor", -1, -1, 1);
					activeSpellHudYOffset = builder.comment("Vertical pixel offset from the anchor.")
							.translation("config.youkaishomecoming.client.hud.active_spell.yOffset")
							.defineInRange("yOffset", 8, -2000, 2000);
					activeSpellHudScale = builder.comment("Font and panel scale.")
							.translation("config.youkaishomecoming.client.hud.active_spell.scale")
							.defineInRange("scale", 1.0, 0.5, 3.0);
				}
				builder.pop();

				builder.translation("config.youkaishomecoming.client.hud.spell_title").push("spell_title");
				{
					spellTitleScale = builder.comment("Spell title font scale during its introduction.")
							.translation("config.youkaishomecoming.client.hud.spell_title.scale")
							.defineInRange("scale", 1.6, 0.5, 3.0);
					spellTitleDockStart = builder.comment("Fraction of show_spell_title duration when movement into the active spell HUD begins.")
							.translation("config.youkaishomecoming.client.hud.spell_title.dockStart")
							.defineInRange("dockStart", 0.68, 0.2, 0.9);
					spellTitleBackgroundScale = builder.comment("Default background image scale; spell presentation fields can override it.")
							.translation("config.youkaishomecoming.client.hud.spell_title.backgroundScale")
							.defineInRange("backgroundScale", 1.0, 0.05, 8.0);
					spellTitleBackgroundX = builder.comment("Default background image horizontal offset in GUI pixels.")
							.translation("config.youkaishomecoming.client.hud.spell_title.backgroundX")
							.defineInRange("backgroundX", 0.0, -4096, 4096);
					spellTitleBackgroundY = builder.comment("Default background image vertical offset in GUI pixels.")
							.translation("config.youkaishomecoming.client.hud.spell_title.backgroundY")
							.defineInRange("backgroundY", 0.0, -4096, 4096);
					spellTitleGradientStart = builder.comment("Default start color of the title background gradient (ARGB).").translation("config.youkaishomecoming.client.hud.spell_title.gradientStart")
							.defineInRange("gradientStart", 0xC0224F96, Integer.MIN_VALUE, Integer.MAX_VALUE);
					spellTitleGradientEnd = builder.comment("Default end color of the title background gradient (ARGB).").translation("config.youkaishomecoming.client.hud.spell_title.gradientEnd")
							.defineInRange("gradientEnd", 0x00224F96, Integer.MIN_VALUE, Integer.MAX_VALUE);
					spellTitleGradientDirection = builder.comment("Direction from the start color to the end color; spell presentation fields can override it.")
							.translation("config.youkaishomecoming.client.hud.spell_title.gradientDirection")
							.defineEnum("gradientDirection", GradientDirection.LEFT_TO_RIGHT);
				}
				builder.pop();

				builder.translation("config.youkaishomecoming.client.hud.combat_status").push("combat_status");
				{
					combatStatusHudEnabled = builder.comment("Show Auto Dodge and control mode status on the HUD.")
							.translation("config.youkaishomecoming.client.hud.combat_status.enabled")
							.define("enabled", true);
					combatStatusHudXAnchor = builder.comment("Horizontal anchor: -1 left, 0 center, 1 right.")
							.translation("config.youkaishomecoming.client.hud.combat_status.xAnchor")
							.defineInRange("xAnchor", -1, -1, 1);
					combatStatusHudXOffset = builder.comment("Horizontal pixel offset from the anchor.")
							.translation("config.youkaishomecoming.client.hud.combat_status.xOffset")
							.defineInRange("xOffset", 8, -2000, 2000);
					combatStatusHudYAnchor = builder.comment("Vertical anchor: -1 top, 0 center, 1 bottom.")
							.translation("config.youkaishomecoming.client.hud.combat_status.yAnchor")
							.defineInRange("yAnchor", 1, -1, 1);
					combatStatusHudYOffset = builder.comment("Vertical pixel offset from the anchor.")
							.translation("config.youkaishomecoming.client.hud.combat_status.yOffset")
							.defineInRange("yOffset", -37, -2000, 2000);
					combatStatusHudScale = builder.comment("Font and panel scale.")
							.translation("config.youkaishomecoming.client.hud.combat_status.scale")
							.defineInRange("scale", 1.0, 0.5, 3.0);
				}
				builder.pop();
			}
			builder.pop();

			spellCardTotemAnimation = builder.comment("Play totem of undying activation animation when casting a spell card.")
					.translation("config.youkaishomecoming.client.spellCardTotemAnimation")
					.define("spellCardTotemAnimation", true);
			feedbackCameraShakeEnabled = builder.comment("Enable client-side camera shake for spell feedback and defeat visuals.")
					.translation("config.youkaishomecoming.client.feedbackCameraShakeEnabled")
					.define("feedbackCameraShakeEnabled", true);
			feedbackCameraShakeScale = builder.comment("Client multiplier for all camera shake (0 disables it).")
					.translation("config.youkaishomecoming.client.feedbackCameraShakeScale")
					.defineInRange("feedbackCameraShakeScale", 1.0, 0.0, 1.0);
			builder.translation("config.youkaishomecoming.client.keys").push("keys");
			{
				danmakuCombatModifierKey = builder.comment("Serialized Minecraft keyboard key held with the combat toggle key to enter or leave manual danmaku combat.")
						.translation("config.youkaishomecoming.client.danmakuCombatModifierKey")
						.define("danmakuCombatModifierKey", "key.keyboard.left.shift");
				danmakuCombatToggleKey = builder.comment("Serialized Minecraft keyboard key pressed with the combat modifier key. Entering requires a cast-ready spell card in the hands, inventory, or Curios.")
						.translation("config.youkaishomecoming.client.danmakuCombatToggleKey")
						.define("danmakuCombatToggleKey", "key.keyboard.f");
				autoDodgePilotControlKey = builder.comment("Serialized Minecraft keyboard key used for assisted Auto Dodge pilot control.")
						.translation("config.youkaishomecoming.client.autoDodgePilotControlKey")
						.define("autoDodgePilotControlKey", "key.keyboard.left.control");
				classicControlForwardKey = builder.comment("Serialized Minecraft keyboard key used to move forward in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlForwardKey")
						.define("classicControlForwardKey", "key.keyboard.up");
				classicControlBackwardKey = builder.comment("Serialized Minecraft keyboard key used to move backward in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlBackwardKey")
						.define("classicControlBackwardKey", "key.keyboard.down");
				classicControlLeftKey = builder.comment("Serialized Minecraft keyboard key used to move left in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlLeftKey")
						.define("classicControlLeftKey", "key.keyboard.left");
				classicControlRightKey = builder.comment("Serialized Minecraft keyboard key used to move right in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlRightKey")
						.define("classicControlRightKey", "key.keyboard.right");
				classicControlAscendKey = builder.comment("Serialized Minecraft keyboard key used to jump or ascend in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlAscendKey")
						.define("classicControlAscendKey", "key.keyboard.right.shift");
				classicControlDescendKey = builder.comment("Serialized Minecraft keyboard key used to sneak or descend in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlDescendKey")
						.define("classicControlDescendKey", "key.keyboard.right.control");
				classicControlFocusKey = builder.comment("Serialized Minecraft keyboard key used for focus and low-speed movement.")
						.translation("config.youkaishomecoming.client.classicControlFocusKey")
						.define("classicControlFocusKey", "key.keyboard.left.shift");
				classicControlToggleKey = builder.comment("Serialized Minecraft keyboard key combined with the focus key to toggle classic controls.")
						.translation("config.youkaishomecoming.client.classicControlToggleKey")
						.define("classicControlToggleKey", "key.keyboard.space");
				classicControlNonSpellKey = builder.comment("Serialized Minecraft keyboard key used to hold-fire a non-spell in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlNonSpellKey")
						.define("classicControlNonSpellKey", "key.keyboard.z");
				classicControlNextSpellKey = builder.comment("Serialized Minecraft keyboard key used to cast the next spell in classic controls.")
						.translation("config.youkaishomecoming.client.classicControlNextSpellKey")
						.define("classicControlNextSpellKey", "key.keyboard.x");
			}
			builder.pop();
			classicControlLowSpeedMultiplier = builder.comment("Fraction of vanilla sprint speed while holding the focus key in classic controls.")
					.translation("config.youkaishomecoming.client.classicControlLowSpeedMultiplier")
					.defineInRange("classicControlLowSpeedMultiplier", 0.5, 0.0, 1.0);

			builder.translation("config.youkaishomecoming.client.preview").push("preview");
			{
				previewBlockTargetX = builder.comment("Default preview block target bottom-center X position")
						.translation("config.youkaishomecoming.client.preview.blockTargetX")
						.defineInRange("blockTargetX", 0.0, -128.0, 128.0);
				previewBlockTargetY = builder.comment("Default preview block target bottom-center Y position")
						.translation("config.youkaishomecoming.client.preview.blockTargetY")
						.defineInRange("blockTargetY", -25.0, -128.0, 128.0);
				previewBlockTargetZ = builder.comment("Default preview block target bottom-center Z position")
						.translation("config.youkaishomecoming.client.preview.blockTargetZ")
						.defineInRange("blockTargetZ", -16.0, -128.0, 128.0);
				previewBlockTargetWidth = builder.comment("Default preview block target width")
						.translation("config.youkaishomecoming.client.preview.blockTargetWidth")
						.defineInRange("blockTargetWidth", 50.0, 0.05, 128.0);
				previewBlockTargetHeight = builder.comment("Default preview block target height")
						.translation("config.youkaishomecoming.client.preview.blockTargetHeight")
						.defineInRange("blockTargetHeight", 50.0, 0.05, 128.0);
				previewBlockTargetDepth = builder.comment("Default preview block target depth")
						.translation("config.youkaishomecoming.client.preview.blockTargetDepth")
						.defineInRange("blockTargetDepth", 64.0, 0.05, 128.0);
			}
			builder.pop();

		}

	}

	public static class Common {
		public final ModConfigSpec.DoubleValue marisaMirrorOrbitRadius;
		public final ModConfigSpec.DoubleValue marisaMirrorOrbitSpeed;
		public final ModConfigSpec.DoubleValue marisaMirrorAimSpeed;
		public final ModConfigSpec.BooleanValue spellMarketEnabled;
		public final ModConfigSpec.ConfigValue<String> spellMarketUrl;
		public final ModConfigSpec.BooleanValue spellMarketAutoSyncEnabled;
		public final ModConfigSpec.ConfigValue<java.util.List<? extends String>> spellMarketAutoSyncTags;
		public final ModConfigSpec.IntValue spellMarketPollMinutes;
		public final ModConfigSpec.IntValue spellMarketMaxSpellsPerTag;
		public final ModConfigSpec.DoubleValue feedbackMaxCameraIntensity;
		public final ModConfigSpec.IntValue feedbackMaxCameraDurationTicks;
		public final ModConfigSpec.DoubleValue feedbackMaxSoundVolume;
		public final ModConfigSpec.DoubleValue feedbackMaxRadius;
		public final ModConfigSpec.IntValue feedbackMaxCuesPerContext;
		public final ModConfigSpec.IntValue feedbackMaxCuesPerObserverTick;

		// Certification analysis hard limits (SpellAnalyzer CERTIFICATION profile, Phase 0)
		public final ModConfigSpec.DoubleValue certificationBudgetMultiplier;
		public final ModConfigSpec.IntValue spellDraftFreeNodeCount;
		public final ModConfigSpec.DoubleValue spellDraftBudgetMultiplier;
		public final ModConfigSpec.LongValue spellDraftExcessNodeCostUnits;
		public final ModConfigSpec.ConfigValue<java.util.List<? extends String>> spellCapabilityPolicies;
		public final ModConfigSpec.BooleanValue spellPermissionCardProgression;
		public final ModConfigSpec.IntValue lastSpellCooldownTicks;
		public final ModConfigSpec.DoubleValue timeoutSpellBombCostMultiplier;
		public final ModConfigSpec.DoubleValue timeoutSpellXpCostMultiplier;

		// Certification gameplay (Phase 2)
		public final ModConfigSpec.BooleanValue certificationEnabled;
		public final ModConfigSpec.IntValue certificationCountdownTicks;
		public final ModConfigSpec.DoubleValue certificationMaxDisplacementPerTick;
		public final ModConfigSpec.BooleanValue certificationEnemyRandomMovementEnabled;
		public final ModConfigSpec.IntValue certificationEnemyWaypointMinTicks;
		public final ModConfigSpec.IntValue certificationEnemyWaypointMaxTicks;
		public final ModConfigSpec.DoubleValue certificationEnemyMaxSpeed;
		public final ModConfigSpec.DoubleValue certificationEnemyAcceleration;
		public final ModConfigSpec.DoubleValue certificationEnemyBoundaryMargin;
		public final ModConfigSpec.DoubleValue certificationEnemyMinimumTravelDistance;
		public final ModConfigSpec.IntValue certificationMaxConcurrentTrials;
		public final ModConfigSpec.LongValue certificationStartCostUnits;
		public final ModConfigSpec.DoubleValue certificationRefundOnFailure;
		public final ModConfigSpec.ConfigValue<String> certificationStartPaymentProvider;
		public final ModConfigSpec.BooleanValue certificationIssueFeeEnabled;
		public final ModConfigSpec.BooleanValue certificationPublicRendering;
		public final ModConfigSpec.IntValue certificationRewardOwnerLockTicks;
		public final ModConfigSpec.BooleanValue certificationRewardNeverDespawn;
		public final ModConfigSpec.DoubleValue certificationFixedArenaHalfSize;

		public final ModConfigSpec.IntValue playerSpellCooldown;
		public final ModConfigSpec.IntValue spellBombCost;
		public final ModConfigSpec.IntValue spellXpCost;
		public final ModConfigSpec.BooleanValue lifePaymentEnabled;
		public final ModConfigSpec.BooleanValue invulFrameForDanmaku;

		// 0.28: bounded, server-authored model presentation requests.
		public final ModConfigSpec.IntValue modelHintMaxTicks;
		public final ModConfigSpec.DoubleValue modelPresentationWalkSpeed;
		public final ModConfigSpec.IntValue spellCardPresentationTicks;

		public final ModConfigSpec.IntValue danmakuMaxResource;
		public final ModConfigSpec.IntValue danmakuMaxPower;
		public final ModConfigSpec.DoubleValue danmakuPowerBonus;
		public final ModConfigSpec.DoubleValue grazeEffectiveness;
		public final ModConfigSpec.IntValue missInvulTime;
		public final ModConfigSpec.IntValue spellHealthInvulTime;
		public final ModConfigSpec.IntValue spellDeclarationInvulnerabilityTicks;
		public final ModConfigSpec.DoubleValue maxPowerLossOnMiss;
		public final ModConfigSpec.IntValue initialResource;
		public final ModConfigSpec.IntValue initialPower;
		public final ModConfigSpec.IntValue beatenDurationTicks;
		public final ModConfigSpec.BooleanValue manualDanmakuCombat;
		public final ModConfigSpec.DoubleValue spellCirclePlayerFadeStartLife;
		public final ModConfigSpec.DoubleValue spellCirclePlayerFadeEndLife;
		public final ModConfigSpec.DoubleValue spellCirclePlayerMinAlpha;
		public final ModConfigSpec.DoubleValue spellCirclePlayerRenderAlphaCutoff;
		public final ModConfigSpec.IntValue spellCircleMaxResourceSubCircles;

		public final ModConfigSpec.IntValue spellReplicaRequiredDanmaku;

		// Autonomous dodge shared by players and the spell preview.
		public final ModConfigSpec.BooleanValue autoDodgeEnabled;
		public final ModConfigSpec.DoubleValue autoDodgeBaseSpeed;
		public final ModConfigSpec.DoubleValue autoDodgeSpeedPerTier;
		public final ModConfigSpec.DoubleValue autoDodgeBaseScanRadius;
		public final ModConfigSpec.DoubleValue autoDodgeScanRadiusPerTier;
		public final ModConfigSpec.DoubleValue autoDodgeControlWeight;
		public final ModConfigSpec.DoubleValue previewPilotArenaHalf;

		Common(ModConfigSpec.Builder builder) {
			builder.translation("config.youkaishomecoming.common.marisa_spell").push("marisa_spell");
			{
				marisaMirrorOrbitRadius = builder.comment("Double Spark shooter orbit radius around its caster, in blocks.")
						.translation("config.youkaishomecoming.common.marisa_spell.mirrorOrbitRadius")
						.defineInRange("mirrorOrbitRadius", 6.0, 0.5, 32.0);
				marisaMirrorOrbitSpeed = builder.comment("Double Spark shooter orbit angular speed in radians per tick; orbit direction is chosen once per cast.")
						.translation("config.youkaishomecoming.common.marisa_spell.mirrorOrbitSpeed")
						.defineInRange("mirrorOrbitSpeed", 0.02, 0.001, 0.5);
				marisaMirrorAimSpeed = builder.comment("Maximum 3D aim change in radians per tick. A new random direction is selected only after reaching the previous direction.")
						.translation("config.youkaishomecoming.common.marisa_spell.mirrorAimSpeed")
						.defineInRange("mirrorAimSpeed", 0.02, 0.001, 0.5);
			}
			builder.pop();
			builder.translation("config.youkaishomecoming.common.spell_market").push("spell_market");
			{
				spellMarketEnabled = builder.comment("Enable spell market browsing and server synchronization")
						.translation("config.youkaishomecoming.common.spell_market.enabled")
						.define("enabled", true);
				spellMarketUrl = builder.comment("Spell market API URL. Automatic imports require HTTPS")
						.translation("config.youkaishomecoming.common.spell_market.url")
						.define("url", "http://149.13.91.92/api/v1");
				spellMarketAutoSyncEnabled = builder.comment("Periodically synchronize configured exact tags")
						.translation("config.youkaishomecoming.common.spell_market.auto_sync_enabled")
						.define("auto_sync_enabled", false);
				spellMarketAutoSyncTags = builder.comment("Exact market tags synchronized by the dedicated server")
						.translation("config.youkaishomecoming.common.spell_market.auto_sync_tags")
						.defineListAllowEmpty("auto_sync_tags", java.util.List.of(), o -> o instanceof String s && !s.isBlank());
				spellMarketPollMinutes = builder.comment("Minimum interval between automatic synchronizations")
						.translation("config.youkaishomecoming.common.spell_market.poll_minutes")
						.defineInRange("poll_minutes", 30, 5, 1440);
				spellMarketMaxSpellsPerTag = builder.comment("Maximum number of managed spells imported for one tag")
						.translation("config.youkaishomecoming.common.spell_market.max_spells_per_tag")
						.defineInRange("max_spells_per_tag", 64, 1, 256);
			}
			builder.pop();
			builder.translation("config.youkaishomecoming.common.feedback").push("feedback");
			{
				feedbackMaxCameraIntensity = builder.comment("Server cap for one camera shake cue intensity")
						.translation("config.youkaishomecoming.common.feedback.maxCameraIntensity")
						.defineInRange("maxCameraIntensity", 2.0, 0.0, 10.0);
				feedbackMaxCameraDurationTicks = builder.comment("Server cap for one camera shake cue duration")
						.translation("config.youkaishomecoming.common.feedback.maxCameraDurationTicks")
						.defineInRange("maxCameraDurationTicks", 40, 1, 100);
				feedbackMaxSoundVolume = builder.comment("Server cap for one spell sound cue volume")
						.translation("config.youkaishomecoming.common.feedback.maxSoundVolume")
						.defineInRange("maxSoundVolume", 4.0, 0.0, 32.0);
				feedbackMaxRadius = builder.comment("Server cap for feedback cue radius in blocks")
						.translation("config.youkaishomecoming.common.feedback.maxRadius")
						.defineInRange("maxRadius", 32.0, 1.0, 128.0);
				feedbackMaxCuesPerContext = builder.comment("Maximum feedback cues emitted by one action context")
						.translation("config.youkaishomecoming.common.feedback.maxCuesPerContext")
						.defineInRange("maxCuesPerContext", 32, 1, 256);
				feedbackMaxCuesPerObserverTick = builder.comment("Maximum merged feedback cues sent to one observer per server tick")
						.translation("config.youkaishomecoming.common.feedback.maxCuesPerObserverTick")
						.defineInRange("maxCuesPerObserverTick", 64, 1, 256);
			}
			builder.pop();
			builder.translation("config.youkaishomecoming.common.certification").push("certification");
			{
				certificationBudgetMultiplier = builder.comment(
						"Multiplier for all certification performance budgets (1.0 = spawn 100000/tick, peak 1000000, projectile-ticks 10000000000, hooks 10000000)")
						.translation("config.youkaishomecoming.common.certification.budgetMultiplier")
						.defineInRange("budgetMultiplier", 1.0, 0.05, 100.0);
				spellDraftFreeNodeCount = builder.comment("Ordinary action and hook nodes included without additional cast cost")
						.translation("config.youkaishomecoming.common.certification.draftFreeNodeCount")
						.defineInRange("draftFreeNodeCount", vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellDraftBudget.DEFAULT_FREE_NODE_COUNT, 0, 4096);
				spellDraftBudgetMultiplier = builder.comment(
						"Multiplier for all new blank-card performance budgets (spawn/tick uses the tier and caster-power formula; 1.0 keeps peak 10000, projectile-ticks 100000000, hooks 1000000)")
						.translation("config.youkaishomecoming.common.certification.draftBudgetMultiplier")
						.defineInRange("draftBudgetMultiplier", 1.0, 0.05, 100.0);
				spellDraftExcessNodeCostUnits = builder.comment("Additional cast-cost units per ordinary node above the card's free allowance")
						.translation("config.youkaishomecoming.common.certification.draftExcessNodeCostUnits")
						.defineInRange("draftExcessNodeCostUnits", vibe.liteming.gensokyodanmaku.content.spell.analysis.SpellDraftBudget.DEFAULT_EXCESS_NODE_COST_UNITS, 0L, 1_000_000L);
				spellCapabilityPolicies = builder.comment(
						"Capability policy overrides, one entry per line as capability_id=allow|experimental|op_only|deny")
						.translation("config.youkaishomecoming.common.certification.capabilityPolicies")
						.defineListAllowEmpty("capabilityPolicies", java.util.List.of(), value -> value instanceof String s
								&& s.length() <= 128 && s.contains("="));
				spellPermissionCardProgression = builder.comment(
						"Default spell permissions: 1=base, Tier 6 or higher unlocks 2=hook, Tier 12 unlocks 3=experimental, operators default to 4; manual player overrides always take precedence")
						.translation("config.youkaishomecoming.common.certification.spellPermissionCardProgression")
						.define("spellPermissionCardProgression", true);
				lastSpellCooldownTicks = builder.comment("Player-shared Last Spell cooldown in ticks")
						.translation("config.youkaishomecoming.common.certification.lastSpellCooldownTicks")
						.defineInRange("lastSpellCooldownTicks", 3600, 0, 72000);
				timeoutSpellBombCostMultiplier = builder.comment("Timeout Spell Bomb-cost multiplier")
						.translation("config.youkaishomecoming.common.certification.timeoutSpellBombCostMultiplier")
						.defineInRange("timeoutSpellBombCostMultiplier", 0.25, 0.01, 100.0);
				timeoutSpellXpCostMultiplier = builder.comment("Timeout Spell XP-cost multiplier")
						.translation("config.youkaishomecoming.common.certification.timeoutSpellXpCostMultiplier")
						.defineInRange("timeoutSpellXpCostMultiplier", 1.0, 0.01, 100.0);
				certificationEnabled = builder.comment("Master switch for the survival spell certification system")
						.translation("config.youkaishomecoming.common.certification.enabled")
						.define("enabled", true);
				certificationCountdownTicks = builder.comment("PREPARE countdown ticks before ACTIVE begins")
						.translation("config.youkaishomecoming.common.certification.countdownTicks")
						.defineInRange("countdownTicks", 100, 20, 600);
				certificationMaxDisplacementPerTick = builder.comment("Max allowed player displacement per tick in blocks (illegal move / teleport protection)")
						.translation("config.youkaishomecoming.common.certification.maxDisplacementPerTick")
						.defineInRange("maxDisplacementPerTick", 8.0, 1.0, 64.0);
				certificationEnemyRandomMovementEnabled = builder.comment("Enable server-authoritative bounded random waypoint movement for the certification enemy")
						.translation("config.youkaishomecoming.common.certification.enemyRandomMovementEnabled")
						.define("enemyRandomMovementEnabled", true);
				certificationEnemyWaypointMinTicks = builder.comment("Minimum dwell ticks per waypoint")
						.translation("config.youkaishomecoming.common.certification.enemyWaypointMinTicks")
						.defineInRange("enemyWaypointMinTicks", 40, 5, 600);
				certificationEnemyWaypointMaxTicks = builder.comment("Maximum dwell ticks per waypoint")
						.translation("config.youkaishomecoming.common.certification.enemyWaypointMaxTicks")
						.defineInRange("enemyWaypointMaxTicks", 120, 10, 1200);
				certificationEnemyMaxSpeed = builder.comment("Certification enemy max speed in blocks/tick")
						.translation("config.youkaishomecoming.common.certification.enemyMaxSpeed")
						.defineInRange("enemyMaxSpeed", 0.5, 0.05, 4.0);
				certificationEnemyAcceleration = builder.comment("Certification enemy acceleration lerp factor (0..1 per tick)")
						.translation("config.youkaishomecoming.common.certification.enemyAcceleration")
						.defineInRange("enemyAcceleration", 0.05, 0.01, 1.0);
				certificationEnemyBoundaryMargin = builder.comment("Waypoint safety margin from the arena walls in blocks")
						.translation("config.youkaishomecoming.common.certification.enemyBoundaryMargin")
						.defineInRange("enemyBoundaryMargin", 2.0, 0.0, 16.0);
				certificationEnemyMinimumTravelDistance = builder.comment("Minimum distance between consecutive waypoints in blocks")
						.translation("config.youkaishomecoming.common.certification.enemyMinimumTravelDistance")
						.defineInRange("enemyMinimumTravelDistance", 6.0, 0.0, 32.0);
				certificationMaxConcurrentTrials = builder.comment("Server-wide maximum concurrent certification trials")
						.translation("config.youkaishomecoming.common.certification.maxConcurrentTrials")
						.defineInRange("maxConcurrentTrials", 3, 1, 64);
				certificationStartCostUnits = builder.comment("Base certification start fee in abstract cost units")
						.translation("config.youkaishomecoming.common.certification.startCostUnits")
						.defineInRange("startCostUnits", 100L, 0L, 1_000_000L);
				certificationRefundOnFailure = builder.comment("Refund ratio of the start fee for normal No-Hit failure and manual abort (SYSTEM_ERROR always refunds in full)")
						.translation("config.youkaishomecoming.common.certification.refundOnFailure")
						.defineInRange("refundOnFailure", 0.5, 0.0, 1.0);
				certificationStartPaymentProvider = builder.comment("Payment provider id for the certification start fee")
						.translation("config.youkaishomecoming.common.certification.startPaymentProvider")
						.define("startPaymentProvider", "youkaishomecoming:experience");
				certificationIssueFeeEnabled = builder.comment("Whether the certified spell issuance fee is deducted on success (otherwise free)")
						.translation("config.youkaishomecoming.common.certification.issueFeeEnabled")
						.define("issueFeeEnabled", false);
				certificationPublicRendering = builder.comment("Whether other players can spectate certification trials")
						.translation("config.youkaishomecoming.common.certification.publicRendering")
						.define("publicRendering", true);
				certificationRewardOwnerLockTicks = builder.comment("Ticks the reward item stays locked to the creator")
						.translation("config.youkaishomecoming.common.certification.rewardOwnerLockTicks")
						.defineInRange("rewardOwnerLockTicks", 600, 0, 12000);
				certificationRewardNeverDespawn = builder.comment("Certified spell reward items never despawn naturally")
						.translation("config.youkaishomecoming.common.certification.rewardNeverDespawn")
						.define("rewardNeverDespawn", true);
				certificationFixedArenaHalfSize = builder.comment("Fixed certification arena half size in blocks (always used, UI selection ignored)")
						.translation("config.youkaishomecoming.common.certification.fixedArenaHalfSize")
						.defineInRange("fixedArenaHalfSize", 64.0, 8.0, 256.0);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.danmaku_battle").push("danmaku_battle");
			{
				playerSpellCooldown = builder.comment("Player item cooldown for using spellcard; advances after danmaku combat")
						.translation("config.youkaishomecoming.common.danmaku_battle.playerSpellCooldown")
						.defineInRange("playerSpellCooldown", 60, 5, 1000);
				spellBombCost = builder.comment("Bomb cost to cast a spellcard inside STG danmaku combat")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellBombCost")
						.defineInRange("spellBombCost", 1, 0, 20);
				spellXpCost = builder.comment("XP levels cost to cast a spellcard outside STG danmaku combat")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellXpCost")
						.defineInRange("spellXpCost", 5, 0, 100);
				lifePaymentEnabled = builder.comment("Allow the life payment provider (high-cost overload casting). Never deducted silently by default")
						.translation("config.youkaishomecoming.common.danmaku_battle.lifePaymentEnabled")
						.define("lifePaymentEnabled", false);
			invulFrameForDanmaku = builder.comment("Enable danmaku damage invulnerability frame against non-player non-youkai mobs.")
					.comment("It's always enabled against player and youkais")
					.translation("config.youkaishomecoming.common.danmaku_battle.invulFrameForDanmaku")
					.define("invulFrameForDanmaku", true);
				danmakuMaxResource = builder.comment("Max resource obtainable from danmaku battle")
						.translation("config.youkaishomecoming.common.danmaku_battle.danmakuMaxResource")
						.defineInRange("danmakuMaxResource", 10, 4, 20);
				danmakuMaxPower = builder.comment("Max Power player can obtain from grazing")
						.translation("config.youkaishomecoming.common.danmaku_battle.danmakuMaxPower")
						.defineInRange("danmakuMaxPower", 4, 1, 20);
				danmakuPowerBonus = builder.comment("Danmaku damage each level of power increase")
						.translation("config.youkaishomecoming.common.danmaku_battle.danmakuPowerBonus")
						.defineInRange("danmakuPowerBonus", 0.25, 0, 1);
				grazeEffectiveness = builder.comment("Multiplier for grazing")
						.translation("config.youkaishomecoming.common.danmaku_battle.grazeEffectiveness")
						.defineInRange("grazeEffectiveness", 1d, 0, 10);
				missInvulTime = builder.comment("Danmaku invulnerability and disabled time when you take a hit")
						.translation("config.youkaishomecoming.common.danmaku_battle.missInvulTime")
						.defineInRange("missInvulTime", 60, 10, 100);
				spellHealthInvulTime = builder.comment("Hit interval while an active spell health bar absorbs danmaku")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellHealthInvulTime")
						.defineInRange("spellHealthInvulTime", 5, 1, 100);
				spellDeclarationInvulnerabilityTicks = builder.comment("Default duration when adding a boss invulnerability action in the spell editor. Existing nodes keep their explicit duration.")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellDeclarationInvulnerabilityTicks")
						.defineInRange("spellDeclarationInvulnerabilityTicks", 100, 0, Integer.MAX_VALUE);
				maxPowerLossOnMiss = builder.comment("Maximum loss of power when you take a hit")
						.translation("config.youkaishomecoming.common.danmaku_battle.maxPowerLossOnMiss")
						.defineInRange("maxPowerLossOnMiss", 1d, 0, 10);
				initialResource = builder.comment("Initial life and bomb when you initiate a danmaku battle")
						.comment("Also is the amount of bomb you get when you lose a life")
						.translation("config.youkaishomecoming.common.danmaku_battle.initialResource")
						.defineInRange("initialResource", 2, 0, 10);
				initialPower = builder.comment("Initial power when you initiate a danmaku battle")
						.translation("config.youkaishomecoming.common.danmaku_battle.initialPower")
						.defineInRange("initialPower", 1, 0, 10);
				beatenDurationTicks = builder.comment("Duration in ticks of the Beaten effect applied on danmaku defeat")
						.comment("1500 ticks = 75 seconds")
						.translation("config.youkaishomecoming.common.danmaku_battle.beatenDurationTicks")
						.defineInRange("beatenDurationTicks", 1500, 1, 1000000);
				manualDanmakuCombat = builder.comment("When true (default), players must enable STG combat manually (Shift+F)")
						.comment("and are not auto-entered by enemy danmaku. When false, restores legacy auto-entry behavior.")
						.translation("config.youkaishomecoming.common.danmaku_battle.manualDanmakuCombat")
						.define("manualDanmakuCombat", true);
				spellCirclePlayerFadeStartLife = builder.comment("Player STG spell circle starts fading below this life (2.8 default; disabled during certification)")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellCirclePlayerFadeStartLife")
						.defineInRange("spellCirclePlayerFadeStartLife", 2.8, 0.5, 20.0);
				spellCirclePlayerFadeEndLife = builder.comment("Player STG spell circle fade reaches its minimum alpha at this life")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellCirclePlayerFadeEndLife")
						.defineInRange("spellCirclePlayerFadeEndLife", 0.0, 0.0, 20.0);
				spellCirclePlayerMinAlpha = builder.comment("Player STG spell circle global alpha floor when life is at 0")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellCirclePlayerMinAlpha")
						.defineInRange("spellCirclePlayerMinAlpha", 0.15, 0.0, 1.0);
				spellCirclePlayerRenderAlphaCutoff = builder.comment("Do not render the player STG spell circle below this global alpha")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellCirclePlayerRenderAlphaCutoff")
						.defineInRange("spellCirclePlayerRenderAlphaCutoff", 0.01, 0.0, 1.0);
				spellCircleMaxResourceSubCircles = builder.comment("Max resource sub-circle slots rendered on the player STG spell circle")
						.translation("config.youkaishomecoming.common.danmaku_battle.spellCircleMaxResourceSubCircles")
						.defineInRange("spellCircleMaxResourceSubCircles", 8, 1, 32);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.model_presentation").push("model_presentation");
			{
				modelHintMaxTicks = builder.comment("Maximum spell-side model hint duration, in ticks.").defineInRange("hintMaxTicks", 72000, 1, Integer.MAX_VALUE);
				modelPresentationWalkSpeed = builder.comment("Minimum horizontal blocks per tick for the model WALK signal; presentation only.")
						.translation("config.youkaishomecoming.common.model_presentation.walkSpeed")
						.defineInRange("walkSpeed", 0.05, 0.0, 1.0);
				spellCardPresentationTicks = builder.comment("Default duration of the floating spell-card presentation, in ticks.")
						.translation("config.youkaishomecoming.common.model_presentation.spellCardPresentationTicks")
						.defineInRange("spellCardPresentationTicks", 40, 1, 1200);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.exposure_compat").push("exposure_compat");
			{
				spellReplicaRequiredDanmaku = builder.comment("Captured danmaku needed to complete one replica film")
						.translation("config.youkaishomecoming.common.exposure_compat.spellReplicaRequiredDanmaku")
						.defineInRange("spellReplicaRequiredDanmaku", 500, 1, 100000);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.auto_dodge").push("auto_dodge");
			{
				// Autonomous dodge shared by preview and players.
				// Player movement is local-client authoritative; keep values aligned on multiplayer.
				autoDodgeEnabled = builder.comment("Master switch for player auto-dodge buff logic")
						.translation("config.youkaishomecoming.common.auto_dodge.enabled")
						.define("enabled", true);
				autoDodgeBaseSpeed = builder.comment("Maximum movement speed of Auto Dodge I")
						.translation("config.youkaishomecoming.common.auto_dodge.baseSpeed")
						.defineInRange("baseSpeed", 0.30, 0.05, 2.0);
				autoDodgeSpeedPerTier = builder.comment("Movement speed added by each Auto Dodge level")
						.translation("config.youkaishomecoming.common.auto_dodge.speedPerTier")
						.defineInRange("speedPerTier", 0.10, 0.0, 1.0);
				autoDodgeBaseScanRadius = builder.comment("Threat scan radius of Auto Dodge I")
						.translation("config.youkaishomecoming.common.auto_dodge.baseScanRadius")
						.defineInRange("baseScanRadius", 12.0, 4.0, 48.0);
				autoDodgeScanRadiusPerTier = builder.comment("Threat scan radius added by each Auto Dodge level")
						.translation("config.youkaishomecoming.common.auto_dodge.scanRadiusPerTier")
						.defineInRange("scanRadiusPerTier", 4.0, 0.0, 24.0);
				autoDodgeControlWeight = builder.comment("Weight of Control-assisted movement relative to automatic navigation and anchor return")
						.translation("config.youkaishomecoming.common.auto_dodge.controlWeight")
						.defineInRange("controlWeight", 2.5, 1.0, 5.0);
				previewPilotArenaHalf = builder.comment("Preview pilot arena half-size in blocks")
						.translation("config.youkaishomecoming.common.auto_dodge.previewArenaHalfSize")
						.defineInRange("previewArenaHalfSize", 12.0, 2.0, 64.0);
			}
			builder.pop();
		}

	}

	public static final ModConfigSpec CLIENT_SPEC;
	public static final Client CLIENT;

	public static final ModConfigSpec COMMON_SPEC;
	public static final Common COMMON;

	static {
		final Pair<Client, ModConfigSpec> client = new ModConfigSpec.Builder().configure(Client::new);
		CLIENT_SPEC = client.getRight();
		CLIENT = client.getLeft();

		final Pair<Common, ModConfigSpec> common = new ModConfigSpec.Builder().configure(Common::new);
		COMMON_SPEC = common.getRight();
		COMMON = common.getLeft();
	}

	/**
	 * Registers any relevant listeners for config
	 */
	public static void init() {
		// registered in GensokyoDanmaku
		// registered in GensokyoDanmaku
	}

}
