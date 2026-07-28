package com.fudgegaming8228.ia.entity;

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
		"b81fc3e0a1c49df292c5df3603ed1545bc4266e54abad6c809463309e663bef4";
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
			"Animation file is not byte-for-byte identical to the supplied file");
		String animationText = Files.readString(animations, StandardCharsets.UTF_8);
		for (String animation : Set.of("idle1", "idle2", "idle3", "walk", "run", "shake", "bark")) {
			check(animationText.contains("\"" + animation + "\""), "Missing animation key: " + animation);
		}

		check(sha256(Files.readAllBytes(texture)).equals(TEXTURE_SHA256),
			"Texture is not byte-for-byte identical to the supplied PNG");
		BufferedImage image = ImageIO.read(texture.toFile());
		check(image != null && image.getWidth() == 128 && image.getHeight() == 128,
			"Dire Wolf texture must remain 128x128");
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
