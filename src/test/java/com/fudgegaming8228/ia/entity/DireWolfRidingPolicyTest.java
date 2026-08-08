package com.fudgegaming8228.ia.entity;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class DireWolfRidingPolicyTest {
	private DireWolfRidingPolicyTest() {
	}

	public static void main(String[] args) throws Exception {
		testMountEligibility();
		testDirectionalInput();
		testSpeedSelection();
		testMountedAnimations();
		testIntegrationWiring();
		System.out.println("Dire Wolf riding policy validation passed.");
	}

	private static void testMountEligibility() {
		check(DireWolfRidingPolicy.canMount(true, true, true, true, true, true, false, false),
			"An owner's live, adult, saddled Dire Wolf should be mountable");
		check(!DireWolfRidingPolicy.canMount(false, true, true, true, true, true, false, false),
			"Wild wolves must not be mountable");
		check(!DireWolfRidingPolicy.canMount(true, false, true, true, true, true, false, false),
			"Baby wolves must not be mountable");
		check(!DireWolfRidingPolicy.canMount(true, true, false, true, true, true, false, false),
			"Non-owners must not mount");
		check(!DireWolfRidingPolicy.canMount(true, true, true, false, true, true, false, false),
			"Unsaddled wolves must not be mountable");
		check(!DireWolfRidingPolicy.canMount(true, true, true, true, true, true, true, false),
			"A second rider must be rejected");
		check(!DireWolfRidingPolicy.canMount(true, true, true, true, true, true, false, true),
			"Mounting during the shake animation must be rejected");
	}

	private static void testDirectionalInput() {
		DireWolfRidingPolicy.RiddenInput forward = DireWolfRidingPolicy.riddenInput(0.0, 1.0);
		check(close(forward.sideways(), 0.0) && close(forward.forward(), 1.0),
			"Forward input must remain full strength");
		DireWolfRidingPolicy.RiddenInput backward = DireWolfRidingPolicy.riddenInput(0.0, -1.0);
		check(close(backward.forward(), -0.35), "Backward input must use the reduced multiplier");
		DireWolfRidingPolicy.RiddenInput strafe = DireWolfRidingPolicy.riddenInput(1.0, 0.0);
		check(close(strafe.sideways(), 0.5), "Strafing must use the reduced multiplier");
		DireWolfRidingPolicy.RiddenInput diagonal = DireWolfRidingPolicy.riddenInput(1.0, 1.0);
		check(diagonal.sideways() * diagonal.sideways() + diagonal.forward() * diagonal.forward() <= 1.000001,
			"Diagonal input must be normalized");
	}

	private static void testSpeedSelection() {
		check(close(DireWolfRidingPolicy.riddenSpeed(0.3, 0.45, false, false), 0.3),
			"Walking must preserve the existing base movement speed");
		check(close(DireWolfRidingPolicy.riddenSpeed(0.3, 0.45, true, false), 0.45),
			"Sprinting must use the already-final centralized run speed");
		check(close(DireWolfRidingPolicy.riddenSpeed(0.3, 0.45, true, true), 0.15),
			"Water must disable sprint speed and reduce directional speed");
	}

	private static void testMountedAnimations() {
		check(DireWolfBehaviorPolicy.selectBaseAnimation(true, false, false, true, true)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.STANDING,
			"A stationary mount must use idle1 despite stale sit or lay state");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(true, true, false, true, true)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.WALKING,
			"A moving mount must use walk");
		check(DireWolfBehaviorPolicy.selectBaseAnimation(true, true, true, true, true)
				== DireWolfBehaviorPolicy.BaseAnimationChoice.RUNNING,
			"A sprinting mount must use run");
	}

	private static void testIntegrationWiring() throws Exception {
		Path project = Path.of(System.getProperty("ia.projectDir")).toAbsolutePath();
		String wolf = Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia/entity/DireWolf.java"),
			StandardCharsets.UTF_8
		);
		String renderer = Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia/client/renderer/DireWolfRenderer.java"),
			StandardCharsets.UTF_8
		);
		String saddleLayer = Files.readString(
			project.resolve(
				"src/main/java/com/fudgegaming8228/ia/client/renderer/layer/DireWolfSaddleLayer.java"
			),
			StandardCharsets.UTF_8
		);
		String livingEntity = Files.readString(
			project.resolve(".gradle-tools/api-26.2-full/net/minecraft/world/entity/LivingEntity.java"),
			StandardCharsets.UTF_8
		);
		String mob = Files.readString(
			project.resolve(".gradle-tools/api-26.2-full/net/minecraft/world/entity/Mob.java"),
			StandardCharsets.UTF_8
		);
		String itemStack = Files.readString(
			project.resolve(".gradle-tools/api-26.2-full/net/minecraft/world/item/ItemStack.java"),
			StandardCharsets.UTF_8
		);
		Path saddleTag = project.resolve(
			"src/main/resources/data/minecraft/tags/entity_type/can_equip_saddle.json"
		);

		check(wolf.contains("implements GeoEntity, PlayerRideableJumping"),
			"Dire Wolf must use vanilla's ride-jump packet architecture");
		check(wolf.contains("EquipmentSlot.SADDLE"), "The real saddle equipment slot must be used");
		check(wolf.contains("&& player.isSecondaryUseActive()\n\t\t\t\t&& stack.is(Items.SADDLE)"),
			"Saddle equipment must require Shift-right-click");
		check(wolf.contains("player.isSecondaryUseActive() && this.canPlayerMount(player)"),
			"Mounting must require Shift-right-click with an empty hand");
		check(wolf.contains("this.pendingMountPlayer = player.getUUID();")
				&& wolf.contains("if (!player.isShiftKeyDown())")
				&& wolf.contains("if (player.startRiding(this))"),
			"Shift mounting must defer until key release because vanilla rejects and dismounts sneaking riders");
		check(wolf.contains("!player.isSecondaryUseActive() && !this.isVehicle()"),
			"Ordinary empty-hand right-click must retain the sit/stand command");
		check(!wolf.contains("DATA_SADDLED"), "A duplicate synchronized saddled boolean must not exist");
		check(wolf.contains("this.setGuaranteedDrop(EquipmentSlot.SADDLE);"),
			"Equipped saddles must retain a guaranteed single death drop");
		check(wolf.contains("super.addAdditionalSaveData(output);")
				&& wolf.contains("super.readAdditionalSaveData(input);"),
			"Dire Wolf persistence must preserve the inherited equipment codec path");
		check(wolf.contains("return this.isOwnedBy(player) && !this.isVehicle();"),
			"Only an owner may shear equipment and occupied wolves must reject it");
		check(wolf.contains("protected Vec3 getRiddenInput(Player controller, Vec3 selfInput)"),
			"Rider input must be consumed through LivingEntity's standard ridden movement hook");
		check(wolf.contains("!player.isPassenger()") && wolf.contains("!this.isRemoved()"),
			"Mount eligibility must reject already-mounted players and removed wolves");
		check(wolf.contains("this.getControllingPassenger() == null"),
			"Server ticks must safely eject forced invalid passengers");
		check(wolf.contains("protected float getRiddenSpeed(Player controller)"),
			"Ridden speed must be selected server-side from centralized constants");
		check(wolf.contains("public boolean canSprint()")
				&& wolf.contains("this.getControllingPassenger() instanceof Player"),
			"Dire Wolf must opt into vanilla mounted Ctrl sprinting for its owner");
		check(wolf.contains("boolean running = moving && controller.isSprinting() && !this.isInWater();"),
			"Mounted Ctrl sprinting must synchronize the running animation state");
		check(wolf.contains("protected void updateControlFlags()"),
			"Riding must suspend goal controls without permanently setting no-AI");
		check(!wolf.contains("setNoAi("), "Riding must never erase AI state with setNoAi");
		check(wolf.contains("!this.isVehicle() && DireWolfBehaviorPolicy.canStartShake("),
			"Shake must remain pending while the wolf is occupied");
		check(renderer.contains("new DireWolfSaddleLayer(context, this)"),
			"The client renderer must register the temporary saddle layer");
		check(saddleLayer.contains("SADDLE_BONE = \"body\""),
			"The saddle item must attach to the existing torso bone");
		check(Files.isRegularFile(saddleTag), "The vanilla saddle-equipment entity tag is missing");

		JsonObject tag = JsonParser.parseString(Files.readString(saddleTag, StandardCharsets.UTF_8))
			.getAsJsonObject();
		check(!tag.get("replace").getAsBoolean(), "The saddle tag must extend, not replace, vanilla values");
		check(tag.getAsJsonArray("values").asList().stream()
				.anyMatch(value -> value.getAsString().equals("ia:dire_wolf")),
			"The saddle tag must accept ia:dire_wolf");
		check(!Files.exists(project.resolve("src/main/resources/assets/ia/textures/entity/dire_wolf_saddle.png")),
			"No custom saddle texture should be introduced for the temporary item layer");
		check(livingEntity.contains("output.store(\"equipment\", EntityEquipment.CODEC, this.equipment);")
				&& livingEntity.contains(
					"this.equipment.setAll(input.read(\"equipment\", EntityEquipment.CODEC)"
				),
			"Minecraft 26.2 must serialize and reload the real equipment container");
		check(mob.contains("output.store(\"drop_chances\", DropChances.CODEC, this.dropChances);")
				&& mob.contains("this.dropChances = input.read(\"drop_chances\", DropChances.CODEC)"),
			"The guaranteed saddle drop marker must persist through save and reload");
		check(mob.contains("this.spawnAtLocation(level, itemStack);")
				&& mob.contains("this.setItemSlot(slot, ItemStack.EMPTY);"),
			"Vanilla death equipment handling must drop and clear the one stored saddle stack");
		check(itemStack.contains("player != null && player.hasInfiniteMaterials()"),
			"Vanilla durability handling must leave creative-mode shears undamaged");
	}

	private static boolean close(double actual, double expected) {
		return Math.abs(actual - expected) < 1.0E-6;
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
