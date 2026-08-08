package com.fudgegaming8228.ia.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

public final class DireWolfValidationTest {
	private static final String ORIGINAL_GEOMETRY_SHA256 =
		"61c2b12d41446786ba020c99490acd9cbc8be83bc112e15898daee8a20a82d6b";
	private static final String ANIMATION_SHA256 =
		"05cd47c16de180f3a986a0528f5b5f44b66c5e812bacde736aca1c1ec3a0ac12";
	private static final String TEXTURE_SHA256 =
		"793c445d6b64f957b20ed3eebc910163279fd941de5e6378683ce5312e188918";
	private static final Set<String> EXPECTED_BONES = Set.of(
		"bone", "upperBody", "head", "head3", "head2", "head4", "body",
		"tail", "leg5", "leg6", "leg4", "leg2", "upperBody2"
	);

	private DireWolfValidationTest() {
	}

	public static void main(String[] args) throws Exception {
		testBehaviorPolicy();
		testAssetsAndResourceNames();
		testKnownRuntimeRegressions();
		System.out.println("Dire Wolf behavior and asset validation passed.");
	}

	private static void testBehaviorPolicy() {
		check(DireWolfBehaviorPolicy.isSafePlayerMotion(
			true, false, false, false, false, true, 0.0F, 0.01, 0.0
		), "Careful crouching should be safe");
		check(DireWolfBehaviorPolicy.isSafePlayerMotion(
			false, false, false, false, false, true, 0.0F, 0.0001, 0.0
		), "Essentially stationary players should be safe");
		check(!DireWolfBehaviorPolicy.isSafePlayerMotion(
			false, false, false, false, false, true, 0.0F, 0.01, 0.0
		), "Normal movement should be unsafe");
		check(!DireWolfBehaviorPolicy.isSafePlayerMotion(
			true, true, false, false, false, true, 0.0F, 0.01, 0.0
		), "Sprinting should remain unsafe while crouching");
		check(!DireWolfBehaviorPolicy.isSafePlayerMotion(
			true, false, false, false, true, true, 0.0F, 0.0, 0.0
		), "Swinging near the wolf should be unsafe");
		check(DireWolfBehaviorPolicy.shouldLay(0.0F), "The laying interval should include zero");
		check(DireWolfBehaviorPolicy.shouldLay(0.199999F), "The laying interval should include rolls below 20%");
		check(!DireWolfBehaviorPolicy.shouldLay(0.2F), "The laying interval should exclude rolls at 20%");
		check(!DireWolfBehaviorPolicy.shouldLay(0.999F), "High rolls should not lay");
		check(DireWolfBehaviorPolicy.canStartShake(true, true, false, false, DireWolf.ACTION_NONE, 0),
			"A dry, grounded, idle wolf should be allowed to shake");
		check(!DireWolfBehaviorPolicy.canStartShake(true, true, true, false, DireWolf.ACTION_NONE, 0),
			"Sitting must block shake");
		check(!DireWolfBehaviorPolicy.canStartShake(true, true, false, true, DireWolf.ACTION_NONE, 0),
			"Fleeing must block shake");
		check(!DireWolfBehaviorPolicy.canStartShake(true, true, false, false, DireWolf.ACTION_BARK, 0),
			"Barking must block shake");
		check(Math.abs(DireWolfBehaviorPolicy.barkPitch(0.0F) - 0.68F) < 0.0001F,
			"The lowest bark pitch must be 0.68");
		check(Math.abs(DireWolfBehaviorPolicy.barkPitch(0.5F) - 0.72F) < 0.0001F,
			"The center bark pitch must be 0.72");
		check(Math.abs(DireWolfBehaviorPolicy.barkPitch(1.0F) - 0.76F) < 0.0001F,
			"The highest bark pitch calculation must be 0.76");
		check(DireWolfBehaviorPolicy.canStartBark(
			true, true, false, DireWolf.ACTION_NONE, false
		), "A live server-side idle wolf must be allowed to bark");
		check(!DireWolfBehaviorPolicy.canStartBark(
			false, true, false, DireWolf.ACTION_NONE, false
		), "The client must not originate bark events");
		check(!DireWolfBehaviorPolicy.canStartBark(
			true, false, false, DireWolf.ACTION_NONE, false
		), "A dead wolf must not bark");
		check(!DireWolfBehaviorPolicy.canStartBark(
			true, true, true, DireWolf.ACTION_NONE, false
		), "A removed wolf must not bark");
		check(!DireWolfBehaviorPolicy.canStartBark(
			true, true, false, DireWolf.ACTION_BARK, false
		), "An active action must block another bark");
		check(!DireWolfBehaviorPolicy.canStartBark(
			true, true, false, DireWolf.ACTION_NONE, true
		), "The synchronized bark timer must reject overlapping barks");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(true, true, false, false)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.RUNNING,
			"Meaningful running must select run");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(true, false, false, false)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.WALKING,
			"Meaningful movement must select walk");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(false, false, true, false)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.SITTING,
			"A stationary sitting wolf must select idle2");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(true, false, true, true)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.WALKING,
			"Movement must override even a stale sitting or laying value");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(false, false, false, true)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.LAYING,
			"A selected stationary laying episode must select idle3");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(false, false, false, false)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.STANDING,
			"A stationary non-sitting wolf must select idle1");
	}

	private static void testAssetsAndResourceNames() throws IOException, NoSuchAlgorithmException {
		Path project = Path.of(System.getProperty("ia.projectDir")).toAbsolutePath();
		Path model = project.resolve("src/main/resources/assets/ia/geckolib/models/dire_wolf.geo.json");
		Path animations = project.resolve("src/main/resources/assets/ia/geckolib/animations/dire_wolf.animation.json");
		Path texture = project.resolve("src/main/resources/assets/ia/textures/entity/dire_wolf.png");

		requireFile(model);
		requireFile(animations);
		requireFile(texture);
		requireFile(project.resolve("src/main/resources/assets/ia/items/dire_wolf_spawn_egg.json"));
		requireFile(project.resolve("src/main/resources/data/ia/loot_table/entities/dire_wolf.json"));
		requireFile(project.resolve("src/main/resources/data/ia/forge/biome_modifier/add_dire_wolf_spawns.json"));
		requireFile(project.resolve("src/main/resources/data/ia/tags/worldgen/biome/dire_wolf_spawns.json"));

		String geometry = Files.readString(model, StandardCharsets.UTF_8);
		check(geometry.contains("\"identifier\": \"geometry.dire_wolf\""), "Geometry identifier was not normalized");
		String restoredGeometry = geometry.replace("geometry.dire_wolf", "geometry.unknown");
		if (restoredGeometry.endsWith("\n")) {
			restoredGeometry = restoredGeometry.substring(0, restoredGeometry.length() - 1);
		}
		check(sha256(restoredGeometry.getBytes(StandardCharsets.UTF_8)).equals(ORIGINAL_GEOMETRY_SHA256),
			"Geometry differs from the supplied file beyond the permitted identifier change and trailing newline");

		Matcher boneMatcher = Pattern.compile("\"name\"\\s*:\\s*\"([^\"]+)\"").matcher(geometry);
		Set<String> foundBones = new java.util.HashSet<>();
		while (boneMatcher.find()) {
			foundBones.add(boneMatcher.group(1));
		}
		check(foundBones.equals(EXPECTED_BONES), "Geometry bone names changed: " + foundBones);

		check(sha256(Files.readAllBytes(animations)).equals(ANIMATION_SHA256),
			"Animation file differs from the validated sitting-root and bark-overlay resource");
		String animationText = Files.readString(animations, StandardCharsets.UTF_8);
		for (String animation : Set.of("idle1", "idle2", "idle3", "walk", "run", "shake", "bark")) {
			check(animationText.contains("\"" + animation + "\""), "Missing animation key: " + animation);
		}
		JsonObject animationRoot = JsonParser.parseString(animationText).getAsJsonObject();
		JsonObject bark = animationRoot.getAsJsonObject("animations").getAsJsonObject("bark");
		check(bark.get("animation_length").getAsDouble() == 0.5, "Bark must remain 0.5 seconds long");
		check(bark.getAsJsonObject("bones").keySet().equals(Set.of("head", "head2", "upperBody2")),
			"Bark must animate only head, head2, and upperBody2");
		JsonObject animationClips = animationRoot.getAsJsonObject("animations");
		checkNeutralRoot(animationClips, "idle1", "0.0", "2.0");
		checkNeutralRoot(animationClips, "idle3", "0.0", "2.0");
		checkNeutralRoot(animationClips, "walk", "0.0", "1.0");
		checkNeutralRoot(animationClips, "run", "0.0", "0.625");
		checkNeutralRoot(animationClips, "shake", "0.0", "1.125");
		check(!bark.getAsJsonObject("bones").has("bone"),
			"Bark must not override the root established by the base controller");
		check(animationClips.getAsJsonObject("idle1").getAsJsonObject("bones").keySet().containsAll(
			Set.of("bone", "leg6", "leg5", "leg4", "leg2", "upperBody", "body", "head", "tail", "head2")
		), "Standing idle must explicitly release all sitting-only body and leg transforms");

		check(sha256(Files.readAllBytes(texture)).equals(TEXTURE_SHA256),
			"Texture is not byte-for-byte identical to the supplied PNG");
		BufferedImage image = ImageIO.read(texture.toFile());
		check(image != null && image.getWidth() == 128 && image.getHeight() == 128,
			"Dire Wolf texture must remain 128x128");
	}

	private static void testKnownRuntimeRegressions() throws IOException {
		Path project = Path.of(System.getProperty("ia.projectDir")).toAbsolutePath();
		String direWolfSource = Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia/entity/DireWolf.java"),
			StandardCharsets.UTF_8
		);
		int goalCreation = direWolfSource.indexOf("this.cautiousPlayerGoal = new CautiousPlayerGoal();");
		int goalRegistration = direWolfSource.indexOf("addGoal(2, this.cautiousPlayerGoal)");
		check(goalCreation >= 0 && goalCreation < goalRegistration,
			"The cautious goal must be constructed inside registerGoals before GoalSelector receives it");

		Path mixinConfig = project.resolve("src/main/resources/ia.mixins.json");
		Path weatherMixin = project.resolve(
			"src/main/java/com/fudgegaming8228/ia/mixin/client/ClientLevelWeatherMixin.java"
		);
		requireFile(mixinConfig);
		requireFile(weatherMixin);
		check(Files.readString(mixinConfig, StandardCharsets.UTF_8).contains("client.ClientLevelWeatherMixin"),
			"The client weather mixin is not declared");
		check(Files.readString(weatherMixin, StandardCharsets.UTF_8).contains("tickWeatherEffects"),
			"The rain impact/audio suppression no longer targets Minecraft 26.2 ClientLevel.tickWeatherEffects");

		Path renderer = project.resolve(
			"src/main/java/com/fudgegaming8228/ia/client/renderer/DireWolfRenderer.java"
		);
		String rendererSource = Files.readString(renderer, StandardCharsets.UTF_8);
		check(rendererSource.contains("GeoEntityRenderer<DireWolf, LivingEntityRenderState>"),
			"The Dire Wolf renderer must use GeckoLib's standard living-entity render state");
		check(!rendererSource.contains("extractRenderState(") && !rendererSource.contains("createRenderState("),
			"The Dire Wolf renderer must not replace GeckoLib's standard render-state lifecycle");
		check(!Files.exists(project.resolve(
			"src/main/java/com/fudgegaming8228/ia/client/renderer/DireWolfRenderState.java"
		)), "The obsolete render state with its conflicting GeckoLib data map must stay removed");

		int cacheField = direWolfSource.indexOf(
			"private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);"
		);
		int cacheGetter = direWolfSource.indexOf("return this.animationCache;");
		check(cacheField >= 0 && cacheGetter > cacheField,
			"Each Dire Wolf must retain and return one persistent GeckoLib animation cache");

		int controllersStart = direWolfSource.indexOf("public void registerControllers");
		int controllersEnd = direWolfSource.indexOf("public AnimatableInstanceCache", controllersStart);
		String controllerSource = direWolfSource.substring(controllersStart, controllersEnd);
		check(controllerSource.contains("wolf.isInSittingPose()")
				&& !controllerSource.contains("wolf.isOrderedToSit()"),
			"The base animation predicate must use only the synchronized vanilla sitting pose");
		check(!direWolfSource.contains("DATA_SITTING"),
			"Dire Wolf must not duplicate vanilla sitting state with a custom data accessor");
		check(direWolfSource.contains("new AnimationController<DireWolf>(BASE_CONTROLLER, 4"),
			"The base controller must retain its four-tick transition");
		check(!controllerSource.contains("forceAnimationReset") && !controllerSource.contains(".reset()"),
			"The base controller must switch animations normally instead of being reset every frame");

		int baseController = controllerSource.indexOf("new AnimationController<DireWolf>(BASE_CONTROLLER");
		int barkController = controllerSource.indexOf("new AnimationController<DireWolf>(BARK_CONTROLLER");
		int shakeController = controllerSource.indexOf("new AnimationController<DireWolf>(SHAKE_CONTROLLER");
		check(baseController >= 0 && baseController < barkController && barkController < shakeController,
			"Controller order must be base, bark overlay, then full-body shake");
		check(direWolfSource.contains("BASE_CONTROLLER = \"base_controller\"")
				&& direWolfSource.contains("BARK_CONTROLLER = \"bark_controller\"")
				&& direWolfSource.contains("SHAKE_CONTROLLER = \"shake_controller\""),
			"Controller names must match the final three-controller architecture");
		int movingCheck = controllerSource.indexOf("boolean moving =");
		int sittingCheck = controllerSource.indexOf("wolf.isInSittingPose()");
		check(movingCheck >= 0 && movingCheck < sittingCheck,
			"Client-visible movement must be evaluated before sitting");
		check(countOccurrences(direWolfSource, "thenLoop(\"idle2\")") == 1,
			"Exactly one Java animation definition may reference idle2");
		check(!controllerSource.contains("triggerableAnim(\"idle2\"")
				&& !controllerSource.contains("receiveTriggeredAnimations"),
			"Idle2 must not be triggerable and inactive trigger controllers must not receive predicates");
		check(controllerSource.contains("new AnimationController<DireWolf>(BARK_CONTROLLER, 1")
				&& controllerSource.contains(".triggerableAnim(BARK_TRIGGER, BARK)"),
			"Bark must be a one-tick triggered overlay");
		check(controllerSource.contains(".triggerableAnim(SHAKE_TRIGGER, SHAKE)")
				&& !controllerSource.contains(".triggerableAnim(BARK_TRIGGER, BARK)\n\t\t\t\t.triggerableAnim(SHAKE_TRIGGER"),
			"Bark and shake must remain on separate controllers");
		int centralBarkStart = direWolfSource.indexOf("private boolean performBark(BarkReason reason)");
		int centralBarkEnd = direWolfSource.indexOf("\n\t@Override", centralBarkStart);
		check(centralBarkStart >= 0 && centralBarkEnd > centralBarkStart,
			"Dire Wolf must retain one central authoritative bark method");
		String centralBarkSource = direWolfSource.substring(centralBarkStart, centralBarkEnd);
		check(centralBarkSource.contains("DireWolfBehaviorPolicy.canStartBark(")
				&& centralBarkSource.contains(
					"this.entityData.set(DATA_BARK_END_TICK, this.tickCount + BARK_WARNING_TICKS);"
				)
				&& centralBarkSource.contains(
					"this.startAction(ACTION_BARK, BARK_WARNING_TICKS, BARK_CONTROLLER, BARK_TRIGGER);"
				)
				&& countOccurrences(centralBarkSource, "this.playSound(") == 1,
			"The central bark method must gate, synchronize, animate, and sound each accepted bark once");
		check(centralBarkSource.contains(
				"DireWolfBehaviorPolicy.barkPitch(this.random.nextFloat())"
			), "Only the central bark path may apply the deeper randomized bark pitch");
		check(direWolfSource.contains("this.performBark(BarkReason.WARNING);")
				&& direWolfSource.contains("this.performBark(BarkReason.AMBIENT);"),
			"Warning and inherited ambient barks must both use the central bark method");
		check(countOccurrences(direWolfSource, "this.performBark(BarkReason.WARNING);") == 1
				&& countOccurrences(direWolfSource, "this.performBark(BarkReason.AMBIENT);") == 1,
			"Each intentional bark caller must have exactly one route to the central bark method");
		int warningStart = direWolfSource.indexOf("private void startWarningBark()");
		int warningEnd = direWolfSource.indexOf("private boolean performBark", warningStart);
		String warningSource = direWolfSource.substring(warningStart, warningEnd);
		check(!warningSource.contains("playSound(") && !warningSource.contains("triggerAnim("),
			"The warning helper must not bypass the central bark sound/animation pair");
		int ambientStart = direWolfSource.indexOf("public void playAmbientSound()");
		int ambientEnd = direWolfSource.indexOf("\n\t@Override", ambientStart + 1);
		String ambientSource = direWolfSource.substring(ambientStart, ambientEnd);
		check(ambientSource.contains("this.performBark(BarkReason.AMBIENT);")
				&& ambientSource.contains("this.makeSound(ambientSound);"),
			"Inherited bark must use the central method while growl, whine, and pant retain vanilla sound handling");
		check(direWolfSource.contains(
				"private static final EntityDataAccessor<Integer> DATA_BARK_END_TICK"
			) && direWolfSource.contains(
				"return this.entityData.get(DATA_BARK_END_TICK) > this.tickCount;"
			), "Bark activity must be represented by a per-wolf synchronized end-tick timer");
		check(direWolfSource.contains("if (DireWolf.this.isActing())"),
			"Warning AI must wait for an active bark or shake to finish before starting its own warning bark");
		check(!direWolfSource.contains("getVoicePitch()"),
			"Bark pitch must not globally alter growl, whine, pant, hurt, death, or other wolf sounds");
		check(direWolfSource.contains(
				"this.startAction(ACTION_BARK, BARK_WARNING_TICKS, BARK_CONTROLLER, BARK_TRIGGER);"
			), "The central bark method must trigger bark_controller/bark from the authoritative entity");
		check(countOccurrences(controllerSource, ".triggerableAnim(BARK_TRIGGER, BARK)") == 1,
			"Exactly one controller must register bark");
		check(countOccurrences(direWolfSource,
			"this.startAction(ACTION_BARK, BARK_WARNING_TICKS, BARK_CONTROLLER, BARK_TRIGGER);") == 1,
			"Exactly one central state transition may trigger bark");
		check(direWolfSource.contains("if (!this.level().isClientSide())")
				&& direWolfSource.contains("this.setInSittingPose(false);"),
			"Owner sit toggling must mutate server state and explicitly clear the synced pose when standing");
	}

	private static void checkNeutralRoot(JsonObject animations, String animationName, String start, String end) {
		JsonObject position = animations.getAsJsonObject(animationName)
			.getAsJsonObject("bones")
			.getAsJsonObject("bone")
			.getAsJsonObject("position");
		check(isZeroVector(position.getAsJsonObject(start).getAsJsonObject("post").getAsJsonArray("vector")),
			animationName + " must reset its root position at " + start);
		check(isZeroVector(position.getAsJsonObject(end).getAsJsonObject("post").getAsJsonArray("vector")),
			animationName + " must reset its root position at " + end);
	}

	private static boolean isZeroVector(com.google.gson.JsonArray vector) {
		return vector.size() == 3
			&& vector.get(0).getAsDouble() == 0
			&& vector.get(1).getAsDouble() == 0
			&& vector.get(2).getAsDouble() == 0;
	}

	private static int countOccurrences(String text, String needle) {
		int count = 0;
		for (int index = 0; (index = text.indexOf(needle, index)) >= 0; index += needle.length()) {
			count++;
		}
		return count;
	}

	private static void requireFile(Path path) {
		check(Files.isRegularFile(path), "Missing required resource: " + path);
	}

	private static String sha256(byte[] data) throws NoSuchAlgorithmException {
		return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
