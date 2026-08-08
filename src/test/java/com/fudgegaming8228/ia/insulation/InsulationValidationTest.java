package com.fudgegaming8228.ia.insulation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.Identifier;

public final class InsulationValidationTest {
	private InsulationValidationTest() {
	}

	public static void main(String[] args) throws Exception {
		testDefinitionsAndWarmth();
		System.out.println("Insulation definitions and warmth formulas passed.");
		testInsertionAndRemoval();
		System.out.println("Insulation insertion and removal logic passed.");
		testRuntimeInteractionDecisions();
		System.out.println("Insulation runtime interaction decisions and slot policy passed.");
		testCodecsAndImmutability();
		System.out.println("Insulation persistent and stream codecs passed.");
		testResourcesAndStaticWiring();
		System.out.println("Insulation resources and static click-handler audit passed.");
	}

	private static void testDefinitionsAndWarmth() {
		checkDefinition(InsulationTypes.FEATHERS, "ia:feathers", "minecraft:feather", 6, 0.06, 0.36, 1);
		checkDefinition(InsulationTypes.MAGMA_CREAM, "ia:magma_cream", "minecraft:magma_cream", 4, 0.10, 0.40, 2);
		checkDefinition(
			InsulationTypes.ADVANCED,
			"ia:advanced_insulation",
			"ia:advanced_insulation",
			3,
			0.15,
			0.45,
			3
		);

		checkClose(InsulationTypes.FEATHERS.warmthPerUnit(), 0.06, "One feather");
		checkClose(6 * InsulationTypes.FEATHERS.warmthPerUnit(), 0.36, "Six feathers");
		checkClose(4 * InsulationTypes.MAGMA_CREAM.warmthPerUnit(), 0.40, "Four magma cream");
		checkClose(3 * InsulationTypes.ADVANCED.warmthPerUnit(), 0.45, "Three advanced");
		checkClose(4 * InsulationTypes.FEATHERS.maximumWarmth(), 1.44, "Maximum feather set");
		checkClose(4 * InsulationTypes.MAGMA_CREAM.maximumWarmth(), 1.60, "Maximum magma set");
		checkClose(4 * InsulationTypes.ADVANCED.maximumWarmth(), 1.80, "Maximum advanced set");
		checkClose(finalDivisor(2.0, 1.44), 3.44, "Netherite plus feathers");
		checkClose(finalDivisor(2.0, 1.60), 3.60, "Netherite plus magma");
		checkClose(finalDivisor(2.0, 1.80), 3.80, "Netherite plus advanced");
		checkClose(finalDivisor(1.8, 1.44), 3.24, "Leather plus feathers");
		checkClose(finalDivisor(1.0, 1.60), 2.60, "Chainmail plus magma");
		checkClose(finalDivisor(2.0, 0.36 + 0.40 + 0.30), 3.06, "Mixed insulation");
		checkClose(finalDivisor(Double.NaN, 1.0), 1.0, "NaN guard");
		checkClose(finalDivisor(2.0, Double.POSITIVE_INFINITY), 1.0, "Infinity guard");
		checkClose(finalDivisor(0.0, -10.0), 1.0, "Minimum divisor guard");
	}

	private static void testInsertionAndRemoval() {
		var feather = InsulationTypes.FEATHERS;
		var magma = InsulationTypes.MAGMA_CREAM;
		var advanced = InsulationTypes.ADVANCED;

		var bulk = InsulationLogic.insertion(null, feather, 64, 64);
		check(bulk.changed() && bulk.inserted() == 6 && bulk.newCount() == 6, "Bulk feather insertion");

		var sameType = InsulationLogic.insertion(InsulationData.of(feather, 2), feather, 3, 3);
		check(sameType.changed() && sameType.inserted() == 3 && sameType.newCount() == 5, "Same-type insertion");

		var remainingRoom = InsulationLogic.insertion(InsulationData.of(feather, 5), feather, 12, 12);
		check(remainingRoom.changed() && remainingRoom.inserted() == 1 && remainingRoom.newCount() == 6, "Capacity clamp");

		var oneAtATime = InsulationLogic.insertion(null, advanced, 2, 1);
		check(oneAtATime.changed() && oneAtATime.inserted() == 1 && oneAtATime.newCount() == 1, "Right-click insertion");

		var wrongType = InsulationLogic.insertion(InsulationData.of(feather, 2), magma, 4, 4);
		check(
			wrongType.status() == InsulationLogic.InsertionStatus.WRONG_TYPE
				&& wrongType.inserted() == 0
				&& wrongType.newCount() == 2,
			"Wrong type must change nothing"
		);

		var full = InsulationLogic.insertion(InsulationData.of(magma, 4), magma, 8, 8);
		check(full.status() == InsulationLogic.InsertionStatus.FULL && full.inserted() == 0, "Full armor consumes nothing");

		var invalid = InsulationLogic.insertion(null, feather, 0, 1);
		check(invalid.status() == InsulationLogic.InsertionStatus.INVALID, "Empty cursor is invalid insertion");

		var unknown = new InsulationData(1, Identifier.fromNamespaceAndPath("oldmod", "removed_type"), 2);
		check(
			InsulationLogic.insertion(unknown, feather, 2, 2).status()
				== InsulationLogic.InsertionStatus.UNKNOWN_STORED_TYPE,
			"Unknown stored type must reject insertion"
		);

		var removed = InsulationLogic.removal(InsulationData.of(feather, 6));
		check(
			removed.changed() && removed.type() == feather && removed.newCount() == 5,
			"Removal returns the canonical definition and decrements once"
		);
		var last = InsulationLogic.removal(InsulationData.of(magma, 1));
		check(last.changed() && last.newCount() == 0, "Last removal reaches zero for component clearing");
		check(InsulationLogic.removal(null).status() == InsulationLogic.RemovalStatus.EMPTY, "Empty armor removal");
		check(
			InsulationLogic.removal(unknown).status() == InsulationLogic.RemovalStatus.UNKNOWN_STORED_TYPE,
			"Unknown removal must not fabricate an item"
		);
		var futureVersion = new InsulationData(99, feather.id(), 3);
		check(
			InsulationLogic.insertion(futureVersion, feather, 1, 1).status()
				== InsulationLogic.InsertionStatus.UNKNOWN_STORED_TYPE,
			"Unsupported versions must not be modified"
		);
		check(
			InsulationLogic.removal(futureVersion).status()
				== InsulationLogic.RemovalStatus.UNKNOWN_STORED_TYPE,
			"Unsupported versions must not fabricate an item"
		);
		check(InsulationLogic.effectiveCount(InsulationData.of(feather, -4), feather) == 0, "Negative count clamp");
		check(InsulationLogic.effectiveCount(InsulationData.of(feather, 99), feather) == 6, "Over-capacity clamp");
	}

	private static void testRuntimeInteractionDecisions() {
		var feather = InsulationTypes.FEATHERS;
		var magma = InsulationTypes.MAGMA_CREAM;
		var advanced = InsulationTypes.ADVANCED;

		var feathersBulk = InsulationInteraction.decide(
			net.minecraft.world.inventory.ClickAction.PRIMARY,
			false,
			feather,
			12,
			true,
			null
		);
		check(
			feathersBulk.decision() == InsulationInteraction.Decision.INSERT_BULK
				&& feathersBulk.amount() == 6
				&& feathersBulk.resultCount() == 6,
			"Feather plus eligible armor must produce INSERT_BULK"
		);
		var magmaBulk = InsulationInteraction.decide(
			net.minecraft.world.inventory.ClickAction.PRIMARY,
			false,
			magma,
			12,
			true,
			null
		);
		check(magmaBulk.decision() == InsulationInteraction.Decision.INSERT_BULK
				&& magmaBulk.amount() == 4,
			"Magma cream plus eligible armor must produce INSERT_BULK");
		var advancedBulk = InsulationInteraction.decide(
			net.minecraft.world.inventory.ClickAction.PRIMARY,
			false,
			advanced,
			12,
			true,
			null
		);
		check(advancedBulk.decision() == InsulationInteraction.Decision.INSERT_BULK
				&& advancedBulk.amount() == 3,
			"Advanced Insulation plus eligible armor must produce INSERT_BULK");

		var insertOne = InsulationInteraction.decide(
			net.minecraft.world.inventory.ClickAction.SECONDARY,
			false,
			feather,
			12,
			true,
			null
		);
		check(insertOne.decision() == InsulationInteraction.Decision.INSERT_ONE
				&& insertOne.amount() == 1,
			"Secondary click with insulation must produce INSERT_ONE");
		var removeOne = InsulationInteraction.decide(
			net.minecraft.world.inventory.ClickAction.SECONDARY,
			true,
			null,
			0,
			true,
			InsulationData.of(feather, 3)
		);
		check(removeOne.decision() == InsulationInteraction.Decision.REMOVE_ONE
				&& removeOne.amount() == 1
				&& removeOne.resultCount() == 2,
			"Secondary click with an empty cursor must produce REMOVE_ONE");
		check(
			InsulationInteraction.decide(
				net.minecraft.world.inventory.ClickAction.PRIMARY,
				true,
				null,
				0,
				true,
				InsulationData.of(feather, 3)
			).decision() == InsulationInteraction.Decision.NOT_AN_INSULATION_INTERACTION,
			"Primary click with an empty cursor must remain vanilla"
		);
		check(
			InsulationInteraction.decide(
				net.minecraft.world.inventory.ClickAction.PRIMARY,
				false,
				magma,
				4,
				true,
				InsulationData.of(feather, 2)
			).decision() == InsulationInteraction.Decision.WRONG_TYPE,
			"Different insulation type must produce WRONG_TYPE"
		);
		check(
			InsulationInteraction.decide(
				net.minecraft.world.inventory.ClickAction.PRIMARY,
				false,
				magma,
				4,
				true,
				InsulationData.of(magma, 4)
			).decision() == InsulationInteraction.Decision.FULL,
			"Full armor must produce FULL"
		);
		check(
			InsulationInteraction.decide(
				net.minecraft.world.inventory.ClickAction.PRIMARY,
				false,
				null,
				1,
				true,
				null
			).decision() == InsulationInteraction.Decision.NOT_AN_INSULATION_INTERACTION,
			"An unrelated carried item must not be intercepted"
		);
		check(
			InsulationInteraction.decide(
				net.minecraft.world.inventory.ClickAction.PRIMARY,
				false,
				feather,
				1,
				false,
				null
			).decision() == InsulationInteraction.Decision.INVALID_TARGET,
			"Non-player or non-insulatable targets must be rejected without interception"
		);
		check(InsulationInteraction.Decision.INSERT_BULK.cancelsVanilla(),
			"Accepted insertion must cancel vanilla swapping");
		check(InsulationInteraction.Decision.WRONG_TYPE.cancelsVanilla(),
			"Recognized wrong-type insertion must cancel vanilla swapping");
		check(!InsulationInteraction.Decision.NOT_AN_INSULATION_INTERACTION.cancelsVanilla(),
			"Unrelated interactions must remain vanilla");
		check(!InsulationInteraction.Decision.INVALID_TARGET.cancelsVanilla(),
			"Invalid storage targets must remain vanilla");

		checkPlayerSlot(true, "Equipped armor slot");
		checkPlayerSlot(true, "Main inventory slot");
		checkPlayerSlot(true, "Hotbar slot");
		checkPlayerSlot(true, "Player inventory slot inside chest menu");
		checkPlayerSlot(false, "Chest storage slot");
		check(!InsulationInteraction.isMutablePlayerSlot(true, true, false, false, false),
			"Crafting output must be rejected");
		check(!InsulationInteraction.isMutablePlayerSlot(true, true, false, true, true),
			"Creative search result slot must be rejected");
	}

	private static void checkPlayerSlot(boolean backedByPlayerInventory, String label) {
		boolean accepted = InsulationInteraction.isMutablePlayerSlot(
			true,
			true,
			backedByPlayerInventory,
			true,
			true
		);
		check(accepted == backedByPlayerInventory, label + " classification");
	}

	private static void testCodecsAndImmutability() {
		InsulationData original = InsulationData.of(InsulationTypes.MAGMA_CREAM, 3);
		var encoded = InsulationData.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
		InsulationData decoded = InsulationData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
		check(original.equals(decoded), "Persistent codec round-trip");

		ByteBuf buffer = Unpooled.buffer();
		try {
			InsulationData.STREAM_CODEC.encode(buffer, original);
			InsulationData streamed = InsulationData.STREAM_CODEC.decode(buffer);
			check(original.equals(streamed), "Stream codec round-trip");
		} finally {
			buffer.release();
		}

		check(InsulationData.class.isRecord(), "Component data must be a record");
		for (var field : InsulationData.class.getDeclaredFields()) {
			if (!Modifier.isStatic(field.getModifiers())) {
				check(Modifier.isFinal(field.getModifiers()), "Component record fields must be final");
			}
		}
		check(
			List.of(InsulationData.class.getRecordComponents()).stream()
				.map(component -> component.getName())
				.toList()
				.equals(List.of("version", "typeId", "count")),
			"Component record fields changed"
		);
	}

	private static void testResourcesAndStaticWiring() throws Exception {
		Path project = Path.of(System.getProperty("ia.projectDir"));
		Path resources = project.resolve("src/main/resources");
		JsonObject tag = parse(resources.resolve("data/ia/tags/item/insulatable_armor.json"));
		JsonArray values = tag.getAsJsonArray("values");
		Set<String> actual = new HashSet<>();
		values.forEach(value -> actual.add(value.getAsString()));
		Set<String> expected = expectedArmor();
		check(actual.equals(expected), "Insulatable armor tag must contain exactly the 24 ordinary armor pieces");
		for (String excluded : List.of(
			"minecraft:elytra",
			"minecraft:turtle_helmet",
			"minecraft:carved_pumpkin",
			"minecraft:player_head",
			"minecraft:skeleton_skull",
			"minecraft:iron_horse_armor",
			"minecraft:wolf_armor",
			"minecraft:shield"
		)) {
			check(!actual.contains(excluded), "Excluded wearable present: " + excluded);
		}

		JsonObject itemAsset = parse(resources.resolve("assets/ia/items/advanced_insulation.json"));
		check(
			"ia:item/advanced_insulation".equals(
				itemAsset.getAsJsonObject("model").get("model").getAsString()
			),
			"Advanced item asset model"
		);
		JsonObject model = parse(resources.resolve("assets/ia/models/item/advanced_insulation.json"));
		check(
			"minecraft:item/phantom_membrane".equals(
				model.getAsJsonObject("textures").get("layer0").getAsString()
			),
			"Advanced placeholder texture"
		);

		String language = Files.readString(resources.resolve("assets/ia/lang/en_us.json"), StandardCharsets.UTF_8);
		for (String key : requiredTranslations()) {
			check(language.contains("\"" + key + "\""), "Missing translation " + key);
		}

		Path recipes = resources.resolve("data/ia/recipe");
		if (Files.isDirectory(recipes)) {
			try (var paths = Files.walk(recipes)) {
				check(
					paths.noneMatch(path -> path.getFileName().toString().contains("advanced_insulation")),
					"Advanced Insulation must have no recipe"
				);
			}
		}
		Path loot = resources.resolve("data/ia/loot_table");
		if (Files.isDirectory(loot)) {
			try (var paths = Files.walk(loot)) {
				for (Path path : paths.filter(Files::isRegularFile).toList()) {
					check(
						!Files.readString(path).contains("ia:advanced_insulation"),
						"Advanced Insulation must have no loot source"
					);
				}
			}
		}

		String component = source(project, "registry/ModDataComponents.java");
		check(component.contains("DeferredRegister.create(Registries.DATA_COMPONENT_TYPE"), "Component DeferredRegister");
		check(component.contains(".persistent(InsulationData.CODEC)"), "Persistent codec registration");
		check(component.contains(".networkSynchronized(InsulationData.STREAM_CODEC)"), "Network codec registration");

		String api = source(project, "insulation/InsulationApi.java");
		check(api.contains("stack.remove(ModDataComponents.INSULATION.get())"), "Zero count must clear component");
		check(api.contains("stack.is(INSULATABLE_ARMOR)"), "Warmth requires insulatable armor");

		String handler = source(project, "insulation/InsulationInventoryHandler.java");
		check(handler.contains("ItemStackedOnOtherEvent.BUS.addListener"), "Supported Forge click hook");
		check(handler.contains("REGISTERED.compareAndSet(false, true)"), "One-time registration guard");
		check(handler.contains("slot.container == player.getInventory()"), "Target slot ownership validation");
		check(handler.contains("slot.allowModification(player)"), "Slot modification validation");
		check(handler.contains("getCarriedSlotAccess().set"), "Normal carried-stack mutation");
		check(handler.contains("getSlot().setByPlayer"), "Normal target-slot mutation");
		check(handler.contains("player.inventoryMenu.broadcastChanges()"), "Creative inventory synchronization path");
		check(handler.contains("player.containerMenu.broadcastChanges()"), "Active menu synchronization path");
		check(handler.contains("[IA] Insulation ItemStackedOnOtherEvent listener registered"),
			"One-time registration diagnostic");
		check(handler.contains("[IA] First insulation stack event:"), "First-event diagnostic");
		check(handler.contains("[IA] First insulation interaction accepted:")
				&& handler.contains("[IA] First insulation interaction rejected:"),
			"First-result diagnostics");
		check(!handler.contains("MinecraftForge.EVENT_BUS"), "Handler must not use the legacy general event bus");
		check(!handler.contains("mayPlace(carried") && !handler.contains("mayPlace(cursor"),
			"Armor interaction must not ask whether insulation can occupy the armor slot");
		check(!handler.contains("if (player.level().isClientSide()) {\n\t\t\treturn false;"),
			"Handler must not reject every client event");

		String interaction = source(project, "insulation/InsulationInteraction.java");
		check(interaction.contains("ClickAction.PRIMARY") && interaction.contains("ClickAction.SECONDARY"),
			"Common pickup click actions");
		for (String decision : List.of(
			"NOT_AN_INSULATION_INTERACTION",
			"INSERT_BULK",
			"INSERT_ONE",
			"REMOVE_ONE",
			"WRONG_TYPE",
			"FULL",
			"INVALID_TARGET",
			"INVALID_DATA"
		)) {
			check(interaction.contains(decision), "Missing common interaction decision " + decision);
		}

		String mod = Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia/IaMod.java"),
			StandardCharsets.UTF_8
		);
		check(countOccurrences(mod, "InsulationInventoryHandler.init();") == 1,
			"Common mod construction must initialize insulation exactly once");
		check(mod.indexOf("InsulationInventoryHandler.init();") < mod.indexOf("FMLEnvironment.dist == Dist.CLIENT"),
			"Insulation registration must not be client-only");

		long clickHandlers;
		long clickRegistrations = 0;
		try (var files = Files.walk(project.resolve("src/main/java"))) {
			var sourceTexts = files.filter(path -> path.toString().endsWith(".java"))
				.map(path -> readUnchecked(path))
				.toList();
			clickHandlers = sourceTexts.stream()
				.filter(text -> text.contains("ItemStackedOnOtherEvent.BUS.addListener"))
				.count();
			clickRegistrations = sourceTexts.stream()
				.mapToLong(text -> countOccurrences(text, "ItemStackedOnOtherEvent.BUS.addListener"))
				.sum();
		}
		check(clickHandlers == 1, "Exactly one insulation click handler must be registered");
		check(clickRegistrations == 1, "Exactly one ItemStackedOnOtherEvent listener call must exist");

		String warmth = source(project, "temperature/ArmorWarmthCalculator.java");
		check(warmth.contains("player.getItemBySlot(EquipmentSlot.HEAD)"), "Helmet-only equipment read");
		check(warmth.contains("player.getItemBySlot(EquipmentSlot.CHEST)"), "Chestplate-only equipment read");
		check(warmth.contains("player.getItemBySlot(EquipmentSlot.LEGS)"), "Leggings-only equipment read");
		check(warmth.contains("player.getItemBySlot(EquipmentSlot.FEET)"), "Boots-only equipment read");
		check(warmth.contains("finalArmorWarmthDivisor(baseDivisor, insulationBonus)"), "Direct warmth addition");
		check(!warmth.contains("getInventory().getNonEquipmentItems"), "Inventory armor must not add warmth");

		String mixin = source(project, "mixin/RepairItemRecipeMixin.java");
		check(mixin.contains("@Mixin(RepairItemRecipe.class)"), "Repair recipe mixin target");
		check(mixin.contains("method = \"canCombine\"") && mixin.contains("@At(\"HEAD\")"), "Repair recipe injection");
		String mixinConfig = Files.readString(resources.resolve("ia.mixins.json"), StandardCharsets.UTF_8);
		check(mixinConfig.contains("\"RepairItemRecipeMixin\""), "Repair mixin configuration");

		String transformations = source(project, "insulation/InsulationTransformationHandler.java");
		check(transformations.contains("AnvilUpdateEvent.BUS.addListener"), "Anvil secondary-insulation safeguard");
		check(transformations.contains("GrindstoneEvent.OnPlaceItem.BUS.addListener"), "Grindstone secondary-insulation safeguard");
	}

	private static Set<String> expectedArmor() {
		Set<String> values = new HashSet<>();
		for (String material : List.of("leather", "chainmail", "iron", "golden", "diamond", "netherite")) {
			for (String slot : List.of("helmet", "chestplate", "leggings", "boots")) {
				values.add("minecraft:" + material + "_" + slot);
			}
		}
		return values;
	}

	private static List<String> requiredTranslations() {
		return List.of(
			"item.ia.advanced_insulation",
			"insulation.ia.type.feathers",
			"insulation.ia.type.magma_cream",
			"insulation.ia.type.advanced",
			"tooltip.ia.insulation.none",
			"tooltip.ia.insulation.installed",
			"tooltip.ia.insulation.unknown",
			"tooltip.ia.insulation.material.tier",
			"tooltip.ia.insulation.material.warmth",
			"tooltip.ia.insulation.material.capacity",
			"tooltip.ia.insulation.material.placeholder",
			"tooltip.ia.insulation.material.use_insert",
			"tooltip.ia.insulation.material.use_remove",
			"message.ia.insulation.wrong_type",
			"message.ia.insulation.full",
			"command.ia.bodytemp.debug.base_armor",
			"command.ia.bodytemp.debug.slot",
			"command.ia.bodytemp.debug.slot_none",
			"command.ia.bodytemp.debug.slot_unknown",
			"command.ia.bodytemp.debug.total_insulation",
			"command.ia.bodytemp.debug.final_warmth"
		);
	}

	private static void checkDefinition(
		InsulationType type,
		String typeId,
		String itemId,
		int capacity,
		double perUnit,
		double maximum,
		int tier
	) {
		check(type.id().toString().equals(typeId), typeId + " type ID");
		check(type.materialItemId().toString().equals(itemId), typeId + " item ID");
		check(type.capacity() == capacity, typeId + " capacity");
		check(type.tier() == tier, typeId + " tier");
		checkClose(type.warmthPerUnit(), perUnit, typeId + " per-unit warmth");
		checkClose(type.maximumWarmth(), maximum, typeId + " maximum warmth");
	}

	private static double finalDivisor(double base, double insulation) {
		return com.fudgegaming8228.ia.temperature.BodyTemperatureCalculator.finalArmorWarmthDivisor(
			base,
			insulation
		);
	}

	private static JsonObject parse(Path path) throws Exception {
		return JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8)).getAsJsonObject();
	}

	private static String source(Path project, String relativePath) throws Exception {
		return Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia").resolve(relativePath),
			StandardCharsets.UTF_8
		);
	}

	private static String readUnchecked(Path path) {
		try {
			return Files.readString(path, StandardCharsets.UTF_8);
		} catch (Exception exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static int countOccurrences(String value, String needle) {
		int count = 0;
		int offset = 0;
		while ((offset = value.indexOf(needle, offset)) >= 0) {
			count++;
			offset += needle.length();
		}
		return count;
	}

	private static void checkClose(double actual, double expected, String label) {
		check(Math.abs(actual - expected) <= 0.000001, label + ": expected " + expected + ", got " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
