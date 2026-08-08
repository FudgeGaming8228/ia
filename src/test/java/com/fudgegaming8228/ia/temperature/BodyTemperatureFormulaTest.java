package com.fudgegaming8228.ia.temperature;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class BodyTemperatureFormulaTest {
	private BodyTemperatureFormulaTest() {
	}

	public static void main(String[] args) throws Exception {
		testOutdoorTarget();
		testShelter();
		testArmor();
		testHeat();
		testDamage();
		testPowderSnow();
		testResources();
		testHudWiring();
		System.out.println("Body-temperature formulas and resources passed.");
	}

	private static void testOutdoorTarget() {
		checkClose(BodyTemperatureCalculator.outdoorTarget(0.0, 98.0, -40.0, 1.6), 98.0, 0.0001, "0% target");
		checkClose(BodyTemperatureCalculator.outdoorTarget(1.0, 98.0, -40.0, 1.6), -40.0, 0.0001, "100% target");
		double previous = 98.0;
		for (int index = 1; index <= 1000; index++) {
			double target = BodyTemperatureCalculator.outdoorTarget(index / 1000.0, 98.0, -40.0, 1.6);
			check(target <= previous && target >= -40.0 && target <= 98.0, "Outdoor target must be continuous and clamped");
			previous = target;
		}
	}

	private static void testShelter() {
		checkClose(BodyTemperatureCalculator.shelterTargetBonus(1.0, 30.0), 0.0, 0.0001, "Outdoor shelter bonus");
		checkClose(BodyTemperatureCalculator.shelterCoolingMultiplier(1.0, 0.4), 1.0, 0.0001, "Outdoor cooling");
		checkClose(BodyTemperatureCalculator.shelterTargetBonus(0.0, 30.0), 30.0, 0.0001, "Indoor shelter bonus");
		checkClose(BodyTemperatureCalculator.shelterCoolingMultiplier(0.0, 0.4), 0.4, 0.0001, "Indoor cooling");
		checkClose(BodyTemperatureCalculator.shelterTargetBonus(0.5, 30.0), 15.0, 0.0001, "Half shelter bonus");
		checkClose(BodyTemperatureCalculator.shelterCoolingMultiplier(0.5, 0.4), 0.7, 0.0001, "Half shelter cooling");
	}

	private static void testArmor() {
		checkArmor(2.0, 2.0, 2.0, 2.0, 2.0, "Netherite");
		checkArmor(1.8, 1.8, 1.8, 1.8, 1.8, "Leather");
		checkArmor(1.5, 1.5, 1.5, 1.5, 1.5, "Gold");
		checkArmor(1.3, 1.3, 1.3, 1.3, 1.3, "Diamond");
		checkArmor(1.2, 1.2, 1.2, 1.2, 1.2, "Iron");
		checkArmor(1.0, 1.0, 1.0, 1.0, 1.0, "Chainmail");
		checkArmor(1.0, 1.0, 1.0, 1.0, 1.0, "No armor");
		checkArmor(1.0, 2.0, 2.0, 1.0, 1.70, "Netherite chest and legs");
		checkArmor(1.0, 1.8, 1.2, 1.0, 1.38, "Leather chest and iron legs");
	}

	private static void checkArmor(
		double helmet, double chest, double legs, double boots, double expected, String label
	) {
		checkClose(
			BodyTemperatureCalculator.armorWarmthDivisor(
				helmet, chest, legs, boots, 0.15, 0.40, 0.30, 0.15
			),
			expected,
			0.0001,
			label
		);
	}

	private static void testHeat() {
		var one = BodyTemperatureCalculator.combineHeat(120.0, 120.0, 3.0, 3.0, 0.25, 140.0, 4.0);
		checkClose(one.targetBonus(), 120.0, 0.0001, "One source target");
		checkClose(one.warmingBonus(), 3.0, 0.0001, "One source warming");
		var several = BodyTemperatureCalculator.combineHeat(100.0, 200.0, 2.5, 5.0, 0.25, 140.0, 4.0);
		checkClose(several.targetBonus(), 125.0, 0.0001, "Secondary target contribution");
		checkClose(several.warmingBonus(), 3.125, 0.0001, "Secondary warming contribution");
		var capped = BodyTemperatureCalculator.combineHeat(120.0, 1000.0, 3.0, 100.0, 0.25, 140.0, 4.0);
		checkClose(capped.targetBonus(), 140.0, 0.0001, "Target cap");
		checkClose(capped.warmingBonus(), 4.0, 0.0001, "Warming cap");
	}

	private static void testDamage() {
		double[][] values = {
			{10.0, 1.0},
			{0.0, 1.2},
			{-10.0, 1.62},
			{-20.0, 2.187},
			{-30.0, 2.95245},
			{-40.0, 3.9858075},
			{-50.0, 5.380840125}
		};
		for (double[] value : values) {
			checkClose(
				BodyTemperatureCalculator.damageRateMultiplier(value[0], 10.0, 1.2, 1.35),
				value[1],
				0.0002,
				"Damage multiplier at " + value[0]
			);
		}
	}

	private static void testPowderSnow() {
		checkClose(BodyTemperatureCalculator.powderSnowTarget(98.0, 10.0), 10.0, 0.0001, "Powder target cap");
		checkClose(BodyTemperatureCalculator.powderSnowCooling(1.5, 4.0, 1.0), 4.0, 0.0001, "Powder cooling");
		checkClose(BodyTemperatureCalculator.powderSnowCooling(1.5, 4.0, 2.0), 2.0, 0.0001, "Netherite powder cooling");
		checkClose(BodyTemperatureCalculator.powderSnowTarget(130.0, 10.0), 10.0, 0.0001, "Heat cannot beat powder target");
	}

	private static void testResources() throws Exception {
		Path project = Path.of(System.getProperty("ia.projectDir"));
		List<Path> jsonFiles;
		try (var paths = Files.walk(project.resolve("src/main/resources/data"))) {
			jsonFiles = paths.filter(path -> path.toString().endsWith(".json")).toList();
		}
		for (Path path : jsonFiles) {
			JsonParser.parseString(Files.readString(path, StandardCharsets.UTF_8));
		}
		Path damageType = project.resolve("src/main/resources/data/ia/damage_type/hypothermia.json");
		JsonObject damage = JsonParser.parseString(Files.readString(damageType)).getAsJsonObject();
		check("hypothermia".equals(damage.get("message_id").getAsString()), "Hypothermia damage type is invalid");
		Path bypass = project.resolve("src/main/resources/data/minecraft/tags/damage_type/bypasses_armor.json");
		check(Files.readString(bypass).contains("ia:hypothermia"), "Hypothermia must bypass armor");
		String language = Files.readString(
			project.resolve("src/main/resources/assets/ia/lang/en_us.json"),
			StandardCharsets.UTF_8
		);
		for (String key : List.of(
			"hud.ia.body_temperature",
			"hud.ia.body_temperature.unsynchronized",
			"hud.ia.body_temperature.status.syncing",
			"hud.ia.body_temperature.status.stable",
			"hud.ia.body_temperature.status.cooling",
			"hud.ia.body_temperature.status.warming",
			"hud.ia.body_temperature.status.powder_snow",
			"hud.ia.body_temperature.status.blizzard",
			"death.attack.hypothermia"
		)) {
			check(language.contains("\"" + key + "\""), "Missing translation " + key);
		}
		String scanner = Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia/temperature/HeatSourceScanner.java")
		);
		check(scanner.contains("state.is(FURNACES) && isLit(state)"), "Unlit furnaces must provide no heat");
		check(scanner.contains("state.is(CAMPFIRES) && isLit(state)"), "Extinguished campfires must provide no heat");
	}

	private static void testHudWiring() throws Exception {
		Path project = Path.of(System.getProperty("ia.projectDir"));
		String hud = source(project, "client/BodyTemperatureHud.java");
		String bootstrap = source(project, "client/ClientWinterBootstrap.java");
		String mod = source(project, "IaMod.java");
		String clientState = source(project, "client/ClientBodyTemperatureState.java");
		String clientConfig = source(project, "config/ClientBodyTemperatureConfig.java");
		String network = source(project, "network/BodyTemperatureNetwork.java");
		String manager = source(project, "temperature/BodyTemperatureManager.java");

		check(
			hud.contains("AddGuiOverlayLayersEvent.BUS.addListener(BodyTemperatureHud::registerLayer)"),
			"Body-temperature HUD must use AddGuiOverlayLayersEvent.BUS"
		);
		check(!hud.contains("MinecraftForge.EVENT_BUS"), "HUD must not use MinecraftForge.EVENT_BUS");
		check(hud.contains("private static boolean listenerRegistered"), "HUD registration needs a one-time guard");
		check(
			hud.contains("locateStack(ForgeLayeredDraw.POST_SLEEP_STACK)"),
			"HUD must locate POST_SLEEP_STACK"
		);
		check(
			hud.contains(".add(LAYER, BodyTemperatureHud::extract)"),
			"HUD must append its independent layer"
		);
		check(!hud.contains("ForgeLayeredDraw.HOTBAR_AND_DECOS"), "HUD must not attach to HOTBAR_AND_DECOS");
		check(!hud.contains("ForgeLayeredDraw.HEALTH_BAR"), "HUD must not attach to HEALTH_BAR");
		check(!hud.contains("canHurtPlayer"), "HUD must not depend on survival-only rendering");
		check(!hud.contains("AFFECT_CREATIVE_PLAYERS"), "HUD visibility must not depend on creative simulation");
		check(
			!hud.contains("|| !ClientBodyTemperatureState.hasServerState()"),
			"Missing sync data must not hide the HUD"
		);
		check(
			hud.contains("hud.ia.body_temperature.unsynchronized")
				&& hud.contains("hud.ia.body_temperature.status.syncing"),
			"HUD must have a fail-visible Syncing state"
		);
		check(hud.contains("PANEL_WIDTH = 132") && hud.contains("PANEL_HEIGHT = 36"), "HUD panel dimensions changed");
		check(
			hud.contains("PANEL_COLOR = 0xC010141C")
				&& hud.contains("BORDER_COLOR = 0xFFE8EEF7")
				&& hud.contains("BAR_BACKGROUND_COLOR = 0xFF151A22"),
			"HUD panel colors must have visible alpha"
		);
		check(
			hud.contains("Identifier.fromNamespaceAndPath(IaMod.MOD_ID, \"body_temperature_hud\")"),
			"HUD layer identifier changed"
		);
		check(
			bootstrap.contains("BodyTemperatureHud.init()")
				&& mod.contains("if (FMLEnvironment.dist == Dist.CLIENT)")
				&& mod.contains("ClientWinterBootstrap.init()"),
			"HUD must initialize early through the guarded physical-client bootstrap"
		);
		check(
			clientConfig.contains("define(\"showBodyTemperatureHud\", true)")
				&& clientConfig.contains("return getOrDefault(SHOW_BODY_TEMPERATURE_HUD, true)"),
			"HUD config must default and fail open to enabled"
		);
		check(
			network.contains(".clientbound()")
				&& network.contains(".addMain(")
				&& network.contains("BodyTemperatureSyncPayload.TYPE"),
			"Body-temperature payload must be clientbound and handled on the main thread"
		);
		check(
			manager.contains("PlayerEvent.PlayerLoggedInEvent.BUS.addListener")
				&& manager.contains("PlayerEvent.PlayerRespawnEvent.BUS.addListener")
				&& manager.contains("PlayerEvent.PlayerChangedDimensionEvent.BUS.addListener")
				&& manager.contains("synchronizeIfNeeded(player, data, tick);"),
			"Body-temperature synchronization lifecycle is incomplete"
		);
		check(
			clientState.contains("synchronizedWithServer = true")
				&& clientState.contains("if (minecraft.level == null || minecraft.player == null)")
				&& !clientState.contains("temperatureF() == 98"),
			"Client synchronized state must accept 98F and reset only when the world/player unloads"
		);
	}

	private static String source(Path project, String relativePath) throws Exception {
		return Files.readString(
			project.resolve("src/main/java/com/fudgegaming8228/ia").resolve(relativePath),
			StandardCharsets.UTF_8
		);
	}

	private static void checkClose(double actual, double expected, double tolerance, String label) {
		check(Math.abs(actual - expected) <= tolerance, label + ": expected " + expected + ", got " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
