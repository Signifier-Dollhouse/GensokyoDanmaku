package dev.xkmc.gensokyodanmaku.init.data;

import dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellAnalysisLimits;
import dev.xkmc.gensokyodanmaku.content.spell.definition.SpellTitleStyle.GradientDirection;
import net.neoforged.neoforge.common.ModConfigSpec;
import dev.xkmc.gensokyodanmaku.content.entity.goal.CompanionFlightMath.*;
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

		// Exposure compat: photo overlay display
		public final ModConfigSpec.DoubleValue photoOverlayAlpha;
		public final ModConfigSpec.DoubleValue photoOverlayScale;
		public final ModConfigSpec.IntValue photoOverlayCorner;
		public final ModConfigSpec.IntValue photoOverlayDuration;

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

			builder.translation("config.youkaishomecoming.client.exposure_compat").push("exposure_compat");
			{
				photoOverlayAlpha = builder.comment("Opacity of the photo thumbnail overlay (0=invisible, 1=opaque)")
						.translation("config.youkaishomecoming.client.exposure_compat.photoOverlayAlpha")
						.defineInRange("photoOverlayAlpha", 0.85, 0, 1);
				photoOverlayScale = builder.comment("Scale of the photo thumbnail overlay")
						.translation("config.youkaishomecoming.client.exposure_compat.photoOverlayScale")
						.defineInRange("photoOverlayScale", 0.25, 0.1, 1.0);
				photoOverlayCorner = builder.comment("Corner for photo overlay: 0=top-left, 1=top-right, 2=bottom-left, 3=bottom-right")
						.translation("config.youkaishomecoming.client.exposure_compat.photoOverlayCorner")
						.defineInRange("photoOverlayCorner", 0, 0, 3);
				photoOverlayDuration = builder.comment("Duration (ticks) to display the photo overlay")
						.translation("config.youkaishomecoming.client.exposure_compat.photoOverlayDuration")
						.defineInRange("photoOverlayDuration", 80, 20, 600);
			}
			builder.pop();
		}

	}

	public static class Common {
        public final ModConfigSpec.EnumValue<TargetMode> companionTargetMode;
        public final ModConfigSpec.DoubleValue companionOffsetX, companionOffsetY, companionOffsetZ, companionMaxSpeed;
        public final ModConfigSpec.IntValue companionUpdateIntervalTicks;
        public final ModConfigSpec.EnumValue<MovementMode> companionMovementMode;
		public final ModConfigSpec.EnumValue<FacingMode> companionFacingMode;
		public final ModConfigSpec.BooleanValue companionAutomaticSlots;
		public final ModConfigSpec.DoubleValue companionSlotSpacing;
		public final ModConfigSpec.IntValue companionPlannerSearchNodes, companionPlannerHorizon, companionPlannerReplanTicks;
		public final ModConfigSpec.BooleanValue spellMarketEnabled;
		public final ModConfigSpec.BooleanValue spellAiGenerationEnabled;
		public final ModConfigSpec.ConfigValue<String> spellAiHeaderPrompt;
		public final ModConfigSpec.IntValue spellAiMaxOutputTokens;
		public final ModConfigSpec.IntValue spellAiMaxRevisions;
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

		public final ModConfigSpec.IntValue youkaifyingTime;
		public final ModConfigSpec.DoubleValue youkaifyingChance;
		public final ModConfigSpec.IntValue youkaifyingConfusionTime;
		public final ModConfigSpec.IntValue youkaifyingThreshold;
		public final ModConfigSpec.IntValue youkaifiedDuration;
		public final ModConfigSpec.IntValue youkaifiedProlongation;

		public final ModConfigSpec.DoubleValue breathingHealingFactor;
		public final ModConfigSpec.IntValue teaHealingPeriod;
		public final ModConfigSpec.IntValue udumbaraDuration;
		public final ModConfigSpec.IntValue udumbaraHealingPeriod;
		public final ModConfigSpec.IntValue udumbaraFullMoonReduction;
		public final ModConfigSpec.IntValue higiHealingPeriod;
		public final ModConfigSpec.DoubleValue fairyHealingFactor;

		public final ModConfigSpec.IntValue frogEatCountForHat;
		public final ModConfigSpec.IntValue frogEatRaiderVillagerSightRange;
		public final ModConfigSpec.IntValue frogEatRaiderVillagerNoSightRange;
		public final ModConfigSpec.BooleanValue koishiAttackEnable;
		public final ModConfigSpec.IntValue koishiAttackCoolDown;
		public final ModConfigSpec.DoubleValue koishiAttackChance;
		public final ModConfigSpec.IntValue koishiAttackDamage;
		public final ModConfigSpec.IntValue koishiAttackBlockCount;

		public final ModConfigSpec.DoubleValue danmakuMinPHPDamage;
		public final ModConfigSpec.DoubleValue danmakuPlayerPHPDamage;
		public final ModConfigSpec.DoubleValue danmakuHealOnHitTarget;
		public final ModConfigSpec.BooleanValue bossDanmakuDefeatOutsideCombat;
		public final ModConfigSpec.IntValue playerDanmakuCooldown;
		public final ModConfigSpec.IntValue playerLaserCooldown;
		public final ModConfigSpec.IntValue playerSpellCooldown;
		public final ModConfigSpec.IntValue playerLaserDuration;
		public final ModConfigSpec.IntValue spellBombCost;
		public final ModConfigSpec.IntValue spellXpCost;
		public final ModConfigSpec.BooleanValue lifePaymentEnabled;
		public final ModConfigSpec.BooleanValue invulFrameForDanmaku;
		public final ModConfigSpec.IntValue danmakuBuffCostTicks;

		public final ModConfigSpec.BooleanValue rumiaNaturalSpawn;
		public final ModConfigSpec.BooleanValue exRumiaConversion;
		public final ModConfigSpec.BooleanValue rumiaDamageCap;
		public final ModConfigSpec.BooleanValue rumiaNoTargetHealing;
		public final ModConfigSpec.BooleanValue rumiaHairbandDrop;

		public final ModConfigSpec.BooleanValue reimuSummonFlesh;
		public final ModConfigSpec.BooleanValue reimuSummonKill;
		public final ModConfigSpec.BooleanValue reimuSummonMoney;
		public final ModConfigSpec.IntValue reimuSummonCost;
		public final ModConfigSpec.BooleanValue reimuHairbandFlightEnable;
		public final ModConfigSpec.BooleanValue reimuExtraDamageCoolDown;
		public final ModConfigSpec.BooleanValue reimuDamageReduction;
		public final ModConfigSpec.BooleanValue canReimuTeleportToOtherDimension;

		public final ModConfigSpec.BooleanValue cirnoSpawn;
		public final ModConfigSpec.DoubleValue cirnoFairyDrop;
		public final ModConfigSpec.BooleanValue fairyAttackYoukaified;
		public final ModConfigSpec.DoubleValue fairySummonReinforcement;

		public final ModConfigSpec.BooleanValue useLegacySpellCards;

		public final ModConfigSpec.BooleanValue smallFairyReplacement;
		public final ModConfigSpec.BooleanValue smallFairyCanBeBeaten;
		public final ModConfigSpec.DoubleValue smallFairySummonReinforcement;
		public final ModConfigSpec.DoubleValue smallFairySummonStrongFairy;
		public final ModConfigSpec.IntValue smallFairyStrength;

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

		// Exposure compat
		public final ModConfigSpec.IntValue exposureCameraCooldown;
		public final ModConfigSpec.BooleanValue exposureDeactivateAfterShot;
		public final ModConfigSpec.IntValue spellReplicaRequiredDanmaku;

		// Shared autonomous dodge — COMMON / youkaishomecoming-common.toml
		public final ModConfigSpec.BooleanValue autoDodgeEnabled;
		public final ModConfigSpec.DoubleValue autoDodgeBaseSpeed;
		public final ModConfigSpec.DoubleValue autoDodgeSpeedPerTier;
		public final ModConfigSpec.DoubleValue autoDodgeBaseScanRadius;
		public final ModConfigSpec.DoubleValue autoDodgeScanRadiusPerTier;
		public final ModConfigSpec.DoubleValue autoDodgeControlWeight;
		public final ModConfigSpec.DoubleValue previewPilotArenaHalf;
		public final ModConfigSpec.BooleanValue youkaiAutoDodgeEnabled;
		public final ModConfigSpec.IntValue youkaiAutoDodgeTickInterval;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeScanRadius;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeHighSpeed;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeLowSpeed;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeMaxSpeed;
		public final ModConfigSpec.IntValue youkaiAutoDodgeThreatTopK;
		public final ModConfigSpec.IntValue youkaiAutoDodgePredictHorizon;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeWallClearanceRadius;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeWallClearanceGain;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeWallClearanceDangerDist;
		public final ModConfigSpec.DoubleValue youkaiAutoDodgeWallClearanceSafeDist;

		Common(ModConfigSpec.Builder builder) {
            builder.translation("config.youkaishomecoming.common.companion_flight").push("companion_flight");
            companionTargetMode = builder.comment("Default target frame. Absolute targets require per-entity coordinates and dimension.")
                    .translation("config.youkaishomecoming.common.companion_flight.targetMode")
                    .defineEnum("targetMode", TargetMode.LEGACY, TargetMode.LEGACY, TargetMode.PLAYER_LOCAL, TargetMode.PLAYER_WORLD);
            companionOffsetX = builder.translation("config.youkaishomecoming.common.companion_flight.offsetX").defineInRange("offsetX", 0.0, -128, 128);
            companionOffsetY = builder.translation("config.youkaishomecoming.common.companion_flight.offsetY").defineInRange("offsetY", 1.6, -128, 128);
            companionOffsetZ = builder.translation("config.youkaishomecoming.common.companion_flight.offsetZ").defineInRange("offsetZ", 0.0, -128, 128);
            companionMaxSpeed = builder.comment("Maximum steering velocity in blocks per tick; position locking ignores this cap.")
                    .translation("config.youkaishomecoming.common.companion_flight.maxSpeed").defineInRange("maxSpeed", 0.85, 0.01, 4.0);
            companionUpdateIntervalTicks = builder.comment("Target position and facing sampling interval in server ticks.")
                    .translation("config.youkaishomecoming.common.companion_flight.updateIntervalTicks").defineInRange("updateIntervalTicks", 1, 1, 200);
            companionMovementMode = builder.translation("config.youkaishomecoming.common.companion_flight.movementMode").defineEnum("movementMode", MovementMode.STEER);
            companionFacingMode = builder.translation("config.youkaishomecoming.common.companion_flight.facingMode").defineEnum("facingMode", FacingMode.TRAVEL);
			companionAutomaticSlots = builder.comment("Assign stable formation slots only for the default daily follow target.")
					.define("automaticSlots", true);
			companionSlotSpacing = builder.defineInRange("slotSpacing", 2.4, 1.0, 8.0);
			companionPlannerSearchNodes = builder.comment("Maximum flying path nodes visited by a blocked daily companion route.")
					.defineInRange("plannerSearchNodes", 96, 32, 512);
			companionPlannerHorizon = builder.comment("Maximum local route horizon in blocks before the route is refreshed.")
					.defineInRange("plannerHorizon", 12, 4, 32);
			companionPlannerReplanTicks = builder.comment("Minimum ticks between blocked-route searches.")
					.defineInRange("plannerReplanTicks", 10, 2, 40);
            builder.pop();
			builder.translation("config.youkaishomecoming.common.spell_ai").push("spell_ai");
			{
				spellAiGenerationEnabled = builder.comment("Enable the editor AI spell generation button and server requests")
						.translation("config.youkaishomecoming.common.spell_ai.enabled")
						.define("enabled", false);
				spellAiHeaderPrompt = builder.comment("Optional administrator header/system prompt prepended to YH spell generation requests")
						.translation("config.youkaishomecoming.common.spell_ai.headerPrompt")
						.define("headerPrompt", "");
				spellAiMaxOutputTokens = builder.comment("AI spell output token baseline; lower purpose limits are raised to this value, higher explicit LLM Core purpose limits are retained")
						.translation("config.youkaishomecoming.common.spell_ai.maxOutputTokens")
						.defineInRange("maxOutputTokens", 10_000, 1, 1_000_000);
				spellAiMaxRevisions = builder.comment("Maximum automatic JSON repair requests after the first draft; 0 delivers the first draft with checker feedback")
						.translation("config.youkaishomecoming.common.spell_ai.maxRevisions")
						.defineInRange("maxRevisions", 2, 0, 5);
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
						.defineInRange("draftFreeNodeCount", dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellDraftBudget.DEFAULT_FREE_NODE_COUNT, 0, 4096);
				spellDraftBudgetMultiplier = builder.comment(
						"Multiplier for all new blank-card performance budgets (spawn/tick uses the tier and caster-power formula; 1.0 keeps peak 10000, projectile-ticks 100000000, hooks 1000000)")
						.translation("config.youkaishomecoming.common.certification.draftBudgetMultiplier")
						.defineInRange("draftBudgetMultiplier", 1.0, 0.05, 100.0);
				spellDraftExcessNodeCostUnits = builder.comment("Additional cast-cost units per ordinary node above the card's free allowance")
						.translation("config.youkaishomecoming.common.certification.draftExcessNodeCostUnits")
						.defineInRange("draftExcessNodeCostUnits", dev.xkmc.gensokyodanmaku.content.spell.analysis.SpellDraftBudget.DEFAULT_EXCESS_NODE_COST_UNITS, 0L, 1_000_000L);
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
			builder.translation("config.youkaishomecoming.common.youkaifying_effect").push("youkaifying_effect");
			{
				youkaifyingChance = builder.comment("Chance for flesh food to add Youkaifying effect for the first time")
						.translation("config.youkaishomecoming.common.youkaifying_effect.youkaifyingChance")
						.defineInRange("youkaifyingChance", 0.2, 0, 1);
				youkaifyingConfusionTime = builder.comment("Confusion time when flesh food to add Youkaifying effect for the first time")
						.translation("config.youkaishomecoming.common.youkaifying_effect.youkaifyingConfusionTime")
						.defineInRange("youkaifyingConfusionTime", 200, 0, 1000000);
				youkaifyingTime = builder.comment("Time for flesh food to add Youkaifying effect")
						.translation("config.youkaishomecoming.common.youkaifying_effect.youkaifyingTime")
						.defineInRange("youkaifyingTime", 1200, 0, 1000000);
				youkaifyingThreshold = builder.comment("Threshold for Youkaifying effect to turn into Youkaified effect")
						.translation("config.youkaishomecoming.common.youkaifying_effect.youkaifyingThreshold")
						.defineInRange("youkaifyingThreshold", 6000, 0, 1000000);
				youkaifiedDuration = builder.comment("Youkaified duration once reached")
						.translation("config.youkaishomecoming.common.youkaifying_effect.youkaifiedDuration")
						.defineInRange("youkaifiedDuration", 24000, 0, 1000000);
				youkaifiedProlongation = builder.comment("Time for flesh food to add Youkaified effect")
						.translation("config.youkaishomecoming.common.youkaifying_effect.youkaifiedProlongation")
						.defineInRange("youkaifiedProlongation", 6000, 0, 1000000);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.food_effect").push("food_effect");
			{
				breathingHealingFactor = builder.comment("Breathing Healing Factor")
						.translation("config.youkaishomecoming.common.food_effect.breathingHealingFactor")
						.defineInRange("breathingHealingFactor", 1.5, 1, 100);
				teaHealingPeriod = builder.comment("Tea Healing Interval")
						.translation("config.youkaishomecoming.common.food_effect.teaHealingPeriod")
						.defineInRange("teaHealingPeriod", 60, 0, 10000);
				udumbaraHealingPeriod = builder.comment("Udumbara effect Healing Interval")
						.translation("config.youkaishomecoming.common.food_effect.udumbaraHealingPeriod")
						.defineInRange("udumbaraHealingPeriod", 60, 0, 10000);
				udumbaraDuration = builder.comment("Udumbara flowering duration")
						.translation("config.youkaishomecoming.common.food_effect.udumbaraDuration")
						.defineInRange("udumbaraDuration", 200, 0, 100000);
				udumbaraFullMoonReduction = builder.comment("Udumbara full moon damage reduction")
						.translation("config.youkaishomecoming.common.food_effect.udumbaraFullMoonReduction")
						.defineInRange("udumbaraFullMoonReduction", 4, 0, 100);
				higiHealingPeriod = builder.comment("Higi Healing Interval")
						.translation("config.youkaishomecoming.common.food_effect.higiHealingPeriod")
						.defineInRange("higiHealingPeriod", 60, 0, 10000);
				fairyHealingFactor = builder.comment("Fairy Healing Factor")
						.translation("config.youkaishomecoming.common.food_effect.fairyHealingFactor")
						.defineInRange("fairyHealingFactor", 2d, 1, 100);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.suwako_hat").push("suwako_hat");
			{
				frogEatCountForHat = builder.comment("Number of raiders with different types frogs need to eat in front of villager to drop Suwako hat")
						.translation("config.youkaishomecoming.common.suwako_hat.frogEatCountForHat")
						.defineInRange("frogEatCountForHat", 3, 1, 10);
				frogEatRaiderVillagerSightRange = builder.comment("Range for villagers with direct sight when frog eat raiders")
						.translation("config.youkaishomecoming.common.suwako_hat.frogEatRaiderVillagerSightRange")
						.defineInRange("frogEatRaiderVillagerSightRange", 20, 1, 64);
				frogEatRaiderVillagerNoSightRange = builder.comment("Range for villagers without direct sight when frog eat raiders")
						.translation("config.youkaishomecoming.common.suwako_hat.frogEatRaiderVillagerNoSightRange")
						.defineInRange("frogEatRaiderVillagerNoSightRange", 10, 1, 64);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.koishi_attack").push("koishi_attack");
			{
				koishiAttackEnable = builder.comment("Enable koishi attack when player has youkaifying or youkaified effect")
						.translation("config.youkaishomecoming.common.koishi_attack.koishiAttackEnable")
						.define("koishiAttackEnable", true);
				koishiAttackCoolDown = builder.comment("Time in ticks for minimum time between koishi attacks")
						.translation("config.youkaishomecoming.common.koishi_attack.koishiAttackCoolDown")
						.defineInRange("koishiAttackCoolDown", 6000, 1, 1000000);
				koishiAttackChance = builder.comment("Chance every tick to do koishi attack")
						.translation("config.youkaishomecoming.common.koishi_attack.koishiAttackChance")
						.defineInRange("koishiAttackChance", 0.001, 0, 1);
				koishiAttackDamage = builder.comment("Koishi attack damage")
						.translation("config.youkaishomecoming.common.koishi_attack.koishiAttackDamage")
						.defineInRange("koishiAttackDamage", 100, 0, 100000000);
				koishiAttackBlockCount = builder.comment("Number of times player needs to consecutively block Koishi attack to get hat")
						.translation("config.youkaishomecoming.common.koishi_attack.koishiAttackBlockCount")
						.defineInRange("koishiAttackBlockCount", 3, 0, 100);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.danmaku_battle").push("danmaku_battle");
			{
				danmakuMinPHPDamage = builder.comment("Minimum damage youkai danmaku will deal against non-player")
						.translation("config.youkaishomecoming.common.danmaku_battle.danmakuMinPHPDamage")
						.defineInRange("danmakuMinPHPDamage", 0.02, 0, 1);
				danmakuPlayerPHPDamage = builder.comment("Minimum damage youkai danmaku will deal against player")
						.translation("config.youkaishomecoming.common.danmaku_battle.danmakuPlayerPHPDamage")
						.defineInRange("danmakuPlayerPHPDamage", 0.1, 0, 1);
				danmakuHealOnHitTarget = builder.comment("When danmaku hits target, heal youkai health by percentage of max health")
						.translation("config.youkaishomecoming.common.danmaku_battle.danmakuHealOnHitTarget")
						.defineInRange("danmakuHealOnHitTarget", 0.2, 0, 1);
				bossDanmakuDefeatOutsideCombat = builder.comment("When a player outside danmaku combat is hit by boss danmaku, apply the Beaten effect")
						.translation("config.youkaishomecoming.common.danmaku_battle.bossDanmakuDefeatOutsideCombat")
						.define("bossDanmakuDefeatOutsideCombat", true);
				playerDanmakuCooldown = builder.comment("Player item cooldown for using danmaku")
						.translation("config.youkaishomecoming.common.danmaku_battle.playerDanmakuCooldown")
						.defineInRange("playerDanmakuCooldown", 20, 5, 1000);
				playerLaserCooldown = builder.comment("Player item cooldown for using laser")
						.translation("config.youkaishomecoming.common.danmaku_battle.playerLaserCooldown")
						.defineInRange("playerLaserCooldown", 80, 5, 1000);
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
				playerLaserDuration = builder.comment("Player laser duration")
						.translation("config.youkaishomecoming.common.danmaku_battle.playerLaserDuration")
						.defineInRange("playerLaserDuration", 100, 5, 1000);
			invulFrameForDanmaku = builder.comment("Enable danmaku damage invulnerability frame against non-player non-youkai mobs.")
					.comment("It's always enabled against player and youkais")
					.translation("config.youkaishomecoming.common.danmaku_battle.invulFrameForDanmaku")
					.define("invulFrameForDanmaku", true);
				danmakuBuffCostTicks = builder.comment("Buff duration (ticks) consumed per danmaku/laser shot when player has youkaified/fairy effect.")
					.comment("Set to 0 to disable buff consumption. Hat bonus bypasses this cost.")
					.translation("config.youkaishomecoming.common.danmaku_battle.danmakuBuffCostTicks")
					.defineInRange("danmakuBuffCostTicks", 40, 0, 10000);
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
				manualDanmakuCombat = builder.comment("When true (default), players must enable STG combat manually (Shift+RMB spell card)")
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

			builder.translation("config.youkaishomecoming.common.rumia").push("rumia");
			{
				rumiaNaturalSpawn = builder.comment("If Rumia would spawn naturally around her nest if the first one goes too far. Does not affect structure spawn")
						.translation("config.youkaishomecoming.common.rumia.rumiaNaturalSpawn")
						.define("rumiaNaturalSpawn", true);
				exRumiaConversion = builder.comment("Enable Ex Rumia conversion when Rumia takes too high damage in one hit")
						.translation("config.youkaishomecoming.common.rumia.exRumiaConversion")
						.define("exRumiaConversion", true);
				rumiaDamageCap = builder.comment("Allow Rumia to cap incoming damage at a factor of max health")
						.translation("config.youkaishomecoming.common.rumia.rumiaDamageCap")
						.define("rumiaDamageCap", true);
				rumiaNoTargetHealing = builder.comment("Enable Rumia healing when having no target")
						.translation("config.youkaishomecoming.common.rumia.rumiaNoTargetHealing")
						.define("rumiaNoTargetHealing", true);
				rumiaHairbandDrop = builder.comment("Enable Ex Rumia hairband drop")
						.translation("config.youkaishomecoming.common.rumia.rumiaHairbandDrop")
						.define("rumiaHairbandDrop", true);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.reimu").push("reimu");
			{
				reimuSummonFlesh = builder.comment("Summon Reimu when player eats flesh in front of villagers")
						.translation("config.youkaishomecoming.common.reimu.reimuSummonFlesh")
						.define("reimuSummonFlesh", true);
				reimuSummonKill = builder.comment("Summon Reimu when player with youkaified/fying effect kills villager in front of other villagers")
						.translation("config.youkaishomecoming.common.reimu.reimuSummonKill")
						.define("reimuSummonKill", true);
				reimuSummonMoney = builder.comment("Summon Reimu when player throws emerald or gold into donation box")
						.translation("config.youkaishomecoming.common.reimu.reimuSummonMoney")
						.define("reimuSummonMoney", true);
				reimuSummonCost = builder.comment("Cost of emerald/gold to summon Reimu")
						.translation("config.youkaishomecoming.common.reimu.reimuSummonCost")
						.defineInRange("reimuSummonCost", 8, 1, 100000);
				reimuHairbandFlightEnable = builder.comment("Enable creative flight on Reimu hairband")
						.translation("config.youkaishomecoming.common.reimu.reimuHairbandFlightEnable")
						.define("reimuHairbandFlightEnable", true);
				reimuExtraDamageCoolDown = builder.comment("Enable non-danmaku extra damage cooldown on Reimu")
						.translation("config.youkaishomecoming.common.reimu.reimuExtraDamageCoolDown")
						.define("reimuExtraDamageCoolDown", true);
				reimuDamageReduction = builder.comment("Enable non-danmaku damage reduction on Reimu")
						.translation("config.youkaishomecoming.common.reimu.reimuDamageReduction")
						.define("reimuDamageReduction", true);
				canReimuTeleportToOtherDimension = builder.comment("If Reimu can be teleported to other dimension")
						.translation("config.youkaishomecoming.common.reimu.canReimuTeleportToOtherDimension")
						.define("canReimuTeleportToOtherDimension", false);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.cirno").push("cirno");
			{
				cirnoSpawn = builder.comment("Toggle for Cirno natural spawns")
						.translation("config.youkaishomecoming.common.cirno.cirnoSpawn")
						.define("cirnoSpawn", true);
				cirnoFairyDrop = builder.comment("Chance for fairy ice crystal to drop")
						.translation("config.youkaishomecoming.common.cirno.cirnoFairyDrop")
						.defineInRange("cirnoFairyDrop", 0.03, 0, 1);
				fairyAttackYoukaified = builder.comment("Fairies will actively attack players with youkaifying/ed effects")
						.translation("config.youkaishomecoming.common.cirno.fairyAttackYoukaified")
						.define("fairyAttackYoukaified", true);
				fairySummonReinforcement = builder.comment("Chance for fairies to summon other fairies when killed by non-danmaku damage")
						.translation("config.youkaishomecoming.common.cirno.fairySummonReinforcement")
						.defineInRange("fairySummonReinforcement", 0.5, 0, 1);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.spell_migration").push("spell_migration");
			{
				useLegacySpellCards = builder.comment("Fallback to legacy Java SpellCard classes instead of data-driven migrated versions.")
						.comment("Read at startup — restart required to apply.")
						.translation("config.youkaishomecoming.common.spell_migration.useLegacySpellCards")
						.define("useLegacySpellCards", false);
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

			builder.translation("config.youkaishomecoming.common.touhou_little_maid").push("touhou_little_maid");
			{
				smallFairyReplacement = builder.comment("Replace Fairies from Touhou Little Maid with a neutral fairy")
						.translation("config.youkaishomecoming.common.touhou_little_maid.smallFairyReplacement")
						.define("smallFairyReplacement", false);
				smallFairyCanBeBeaten = builder.comment("Allow small fairies to enter the Beaten state instead of dying")
						.translation("config.youkaishomecoming.common.touhou_little_maid.smallFairyCanBeBeaten")
						.define("smallFairyCanBeBeaten", false);
				smallFairySummonReinforcement = builder.comment("Chance for small fairies to summon other fairies when killed by non-danmaku damage")
						.translation("config.youkaishomecoming.common.touhou_little_maid.smallFairySummonReinforcement")
						.defineInRange("smallFairySummonReinforcement", 0.25, 0, 1);
				smallFairySummonStrongFairy = builder.comment("Chance for small fairies to summon stronger fairies when they are set to summon reinforcements")
						.translation("config.youkaishomecoming.common.touhou_little_maid.smallFairySummonStrongFairy")
						.defineInRange("smallFairySummonStrongFairy", 0.1, 0, 1);
				smallFairyStrength = builder.comment("Small Fairy spellcard strength")
						.translation("config.youkaishomecoming.common.touhou_little_maid.smallFairyStrength")
						.defineInRange("smallFairyStrength", 2, 0, 4);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.exposure_compat").push("exposure_compat");
			{
				exposureCameraCooldown = builder.comment("Cooldown (ticks) applied to camera after photographing danmaku")
						.translation("config.youkaishomecoming.common.exposure_compat.exposureCameraCooldown")
						.defineInRange("exposureCameraCooldown", 40, 0, 600);
				exposureDeactivateAfterShot = builder.comment("Whether to exit viewfinder after photographing danmaku")
						.translation("config.youkaishomecoming.common.exposure_compat.exposureDeactivateAfterShot")
						.define("exposureDeactivateAfterShot", true);
				spellReplicaRequiredDanmaku = builder.comment("Captured danmaku needed to complete one replica film")
						.translation("config.youkaishomecoming.common.exposure_compat.spellReplicaRequiredDanmaku")
						.defineInRange("spellReplicaRequiredDanmaku", 500, 1, 100000);
			}
			builder.pop();

			builder.translation("config.youkaishomecoming.common.auto_dodge").push("auto_dodge");
			{
				builder.comment("Autonomous dodge shared by preview, players and live youkai entities.",
						"Player movement is local-client authoritative; keep client values aligned on multiplayer.");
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

				builder.comment("Server-side autonomous dodge for live YoukaiEntity instances.");
			youkaiAutoDodgeEnabled = builder.comment("Enable the server-side pilot for youkai with the Auto Dodge effect")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiEnabled")
						.define("youkaiEnabled", true);
				youkaiAutoDodgeTickInterval = builder.comment("Ticks between full youkai threat scans; the last dodge velocity is held between scans")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiTickInterval")
						.defineInRange("youkaiTickInterval", 2, 1, 20);
				youkaiAutoDodgeScanRadius = builder.comment("Youkai threat scan radius in blocks")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiScanRadius")
						.defineInRange("youkaiScanRadius", 16.0, 4.0, 48.0);
				youkaiAutoDodgeHighSpeed = builder.comment("Youkai pilot high speed")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiHighSpeed")
						.defineInRange("youkaiHighSpeed", 0.3, 0.05, 2.0);
				youkaiAutoDodgeLowSpeed = builder.comment("Youkai pilot low speed")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiLowSpeed")
						.defineInRange("youkaiLowSpeed", 0.14, 0.02, 1.0);
				youkaiAutoDodgeMaxSpeed = builder.comment("Hard cap for pilot-applied youkai velocity")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiMaxSpeed")
						.defineInRange("youkaiMaxSpeed", 0.5, 0.05, 2.0);
				youkaiAutoDodgeThreatTopK = builder.comment("Max threats retained per youkai scan")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiThreatTopK")
						.defineInRange("youkaiThreatTopK", 32, 4, 128);
				youkaiAutoDodgePredictHorizon = builder.comment("Youkai prediction horizon in ticks")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiPredictHorizon")
						.defineInRange("youkaiPredictHorizon", 8, 2, 30);
				youkaiAutoDodgeWallClearanceRadius = builder.comment("Youkai soft wall-clearance probe radius (0 = off)")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiWallClearanceRadius")
						.defineInRange("youkaiWallClearanceRadius", 1.5, 0.0, 8.0);
				youkaiAutoDodgeWallClearanceGain = builder.comment("Youkai soft wall-repulsion gain")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiWallClearanceGain")
						.defineInRange("youkaiWallClearanceGain", 0.75, 0.0, 10.0);
				youkaiAutoDodgeWallClearanceDangerDist = builder.comment("Youkai threat clearance below which wall bias is disabled")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiWallClearanceDangerDist")
						.defineInRange("youkaiWallClearanceDangerDist", 0.85, 0.05, 8.0);
				youkaiAutoDodgeWallClearanceSafeDist = builder.comment("Youkai threat clearance at which full wall bias is applied")
						.translation("config.youkaishomecoming.common.auto_dodge.youkaiWallClearanceSafeDist")
						.defineInRange("youkaiWallClearanceSafeDist", 2.5, 0.1, 16.0);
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
