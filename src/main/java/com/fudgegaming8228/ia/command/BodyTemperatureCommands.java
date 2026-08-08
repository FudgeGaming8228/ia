package com.fudgegaming8228.ia.command;

import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import com.fudgegaming8228.ia.temperature.BodyTemperatureApi;
import com.fudgegaming8228.ia.temperature.ArmorWarmthCalculator;
import com.fudgegaming8228.ia.temperature.BodyTemperatureCalculator;
import com.fudgegaming8228.ia.temperature.BodyTemperatureData;
import com.fudgegaming8228.ia.temperature.BodyTemperatureManager;
import com.fudgegaming8228.ia.winter.WinterEnvironment;
import com.fudgegaming8228.ia.winter.WinterAtmosphere;
import com.fudgegaming8228.ia.winter.WinterProgressionManager;
import com.fudgegaming8228.ia.winter.WinterStage;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class BodyTemperatureCommands {
	private BodyTemperatureCommands() {
	}

	public static void init() {
		RegisterCommandsEvent.BUS.addListener(BodyTemperatureCommands::register);
	}

	private static void register(RegisterCommandsEvent event) {
		event.getDispatcher().register(
			Commands.literal("bodytemp")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(
					Commands.literal("get")
						.executes(context -> get(context.getSource(), context.getSource().getPlayerOrException()))
						.then(
							Commands.argument("player", EntityArgument.player())
								.executes(context -> get(
									context.getSource(),
									EntityArgument.getPlayer(context, "player")
								))
						)
				)
				.then(
					Commands.literal("set")
						.then(
							Commands.argument("player", EntityArgument.player())
								.then(
									Commands.argument("temperature", DoubleArgumentType.doubleArg(-10000.0, 10000.0))
										.executes(context -> set(
											context.getSource(),
											EntityArgument.getPlayer(context, "player"),
											DoubleArgumentType.getDouble(context, "temperature")
										))
								)
						)
				)
				.then(
					Commands.literal("reset")
						.executes(context -> reset(context.getSource(), context.getSource().getPlayerOrException()))
						.then(
							Commands.argument("player", EntityArgument.player())
								.executes(context -> reset(
									context.getSource(),
									EntityArgument.getPlayer(context, "player")
								))
						)
				)
				.then(
					Commands.literal("debug")
						.executes(context -> debug(context.getSource(), context.getSource().getPlayerOrException()))
						.then(
							Commands.argument("player", EntityArgument.player())
								.executes(context -> debug(
									context.getSource(),
									EntityArgument.getPlayer(context, "player")
								))
						)
				)
		);
	}

	private static int get(CommandSourceStack source, ServerPlayer player) {
		BodyTemperatureData data = BodyTemperatureApi.get(player);
		source.sendSuccess(
			() -> Component.literal(String.format(
				Locale.ROOT,
				"%s: %.2f°F, target %.2f°F, rate %+.3f°F/s, frozen hearts=%s, damage active=%s",
				player.getScoreboardName(),
				data.temperatureF(),
				data.localTargetF(),
				data.signedRateFPerSecond(),
				data.frozenHearts(),
				data.temperatureF() <= BodyTemperatureConfig.damageThreshold()
			)),
			false
		);
		return 1;
	}

	private static int set(CommandSourceStack source, ServerPlayer player, double temperature) {
		BodyTemperatureData data = BodyTemperatureApi.get(player);
		data.setTemperatureF(temperature);
		BodyTemperatureManager.syncNow(player, data);
		source.sendSuccess(
			() -> Component.literal(String.format(
				Locale.ROOT,
				"Set %s body temperature to %.2f°F.",
				player.getScoreboardName(),
				data.temperatureF()
			)),
			true
		);
		return 1;
	}

	private static int reset(CommandSourceStack source, ServerPlayer player) {
		BodyTemperatureData data = BodyTemperatureApi.get(player);
		data.reset();
		BodyTemperatureManager.syncNow(player, data);
		source.sendSuccess(
			() -> Component.literal("Reset " + player.getScoreboardName() + " body temperature to normal."),
			true
		);
		return 1;
	}

	private static int debug(CommandSourceStack source, ServerPlayer player) {
		BodyTemperatureData data = BodyTemperatureApi.get(player);
		double multiplier = BodyTemperatureCalculator.damageRateMultiplier(
			data.temperatureF(),
			BodyTemperatureConfig.damageThreshold(),
			BodyTemperatureConfig.ZERO_DEGREE_RATE_MULTIPLIER.get(),
			BodyTemperatureConfig.NEGATIVE_TEN_DEGREE_STEP_MULTIPLIER.get()
		);
		double interval = multiplier > 0.0
			? BodyTemperatureConfig.BASE_DAMAGE_INTERVAL_TICKS_AT_10F.get() / multiplier
			: Double.POSITIVE_INFINITY;
		WinterStage stage = WinterEnvironment.globalStage(player.level().getServer());
		var winter = WinterProgressionManager.getData(player.level().getServer());
		double normalOutdoorTarget = BodyTemperatureCalculator.outdoorTarget(
			data.winterSeverity(),
			BodyTemperatureConfig.normalTemperature(),
			BodyTemperatureConfig.FINAL_OUTDOOR_TARGET_F.get(),
			BodyTemperatureConfig.OUTDOOR_TARGET_EXPONENT.get()
		);
		double normalWeatherMultiplier = BodyTemperatureCalculator.snowfallMultiplier(
			data.snowing(),
			data.outdoorExposure(),
			BodyTemperatureConfig.SNOWFALL_COOLING_MULTIPLIER.get()
		);
		String message = String.format(
			Locale.ROOT,
			"%s temp=%.2f°F severity=%.4f stage=%d/%s normalOutdoorTarget=%.2f°F blizzardOutdoorTarget=%.2f°F peakBlizzardTarget=%.2f°F exposure=%.3f shelter=%.3f shelterBonus=%.2f°F ambientTarget=%.2f°F snowing=%s blizzard=%s phase=%s intensity=%.3f wind=%.1fdeg snowDensity=%.2f accumulationMultiplier=%.2f baseCooling=%.3f normalWeatherMultiplier=%.3f effectiveWeatherMultiplier=%.3f armorDivisor=%.3f effectiveCooling=%.3f strongestHeat=%s heatTarget=%.2f°F heatWarming=%.3f°F/s finalTarget=%.2f°F powderSnow=%s rate=%+.3f°F/s damageMultiplier=%.3f accumulator=%.2f nextInterval=%s syncAge=%d ticks",
			player.getScoreboardName(),
			data.temperatureF(),
			data.winterSeverity(),
			stage.index(),
			stage.displayName(),
			normalOutdoorTarget,
			data.outdoorTargetF(),
			com.fudgegaming8228.ia.config.WinterConfig.blizzardOutdoorTargetF(),
			data.outdoorExposure(),
			data.shelterFactor(),
			data.shelterBonusF(),
			data.ambientTargetF(),
			data.snowing(),
			winter.blizzardActive(),
			winter.blizzardPhase().name().toLowerCase(Locale.ROOT),
			winter.blizzardIntensity(),
			Math.toDegrees(winter.blizzardWindAngleRadians()),
			WinterEnvironment.snowDensity(player.level().getServer()),
			WinterAtmosphere.accumulationMultiplier(data.winterSeverity(), winter.blizzardIntensity()),
			data.baseCoolingRate(),
			normalWeatherMultiplier,
			data.weatherMultiplier(),
			data.armorWarmthDivisor(),
			data.effectiveCoolingRate(),
			data.strongestHeatSource() == null ? "none" : data.strongestHeatSource().name().toLowerCase(Locale.ROOT),
			data.combinedHeatTargetBonus(),
			data.combinedHeatWarmingBonus(),
			data.localTargetF(),
			data.powderSnow(),
			data.signedRateFPerSecond(),
			multiplier,
			data.damageAccumulator(),
			Double.isFinite(interval) ? String.format(Locale.ROOT, "%.1f ticks", interval) : "inactive",
			data.lastSyncTick() == Long.MIN_VALUE ? -1L : player.level().getGameTime() - data.lastSyncTick()
		);
		source.sendSuccess(() -> Component.literal(message), false);
		sendArmorWarmthDebug(source, player);
		return 1;
	}

	private static void sendArmorWarmthDebug(CommandSourceStack source, ServerPlayer player) {
		ArmorWarmthCalculator.WarmthBreakdown warmth = ArmorWarmthCalculator.breakdown(player);
		source.sendSuccess(
			() -> Component.translatable(
				"command.ia.bodytemp.debug.base_armor",
				formatMultiplier(warmth.baseDivisor())
			),
			false
		);
		source.sendSuccess(() -> insulationLine("slot.ia.helmet", warmth.helmet()), false);
		source.sendSuccess(() -> insulationLine("slot.ia.chestplate", warmth.chestplate()), false);
		source.sendSuccess(() -> insulationLine("slot.ia.leggings", warmth.leggings()), false);
		source.sendSuccess(() -> insulationLine("slot.ia.boots", warmth.boots()), false);
		source.sendSuccess(
			() -> Component.translatable(
				"command.ia.bodytemp.debug.total_insulation",
				formatMultiplier(warmth.insulationBonus())
			),
			false
		);
		source.sendSuccess(
			() -> Component.translatable(
				"command.ia.bodytemp.debug.final_warmth",
				formatMultiplier(warmth.finalDivisor())
			),
			false
		);
	}

	private static Component insulationLine(
		String slotTranslationKey,
		com.fudgegaming8228.ia.insulation.InsulationApi.View view
	) {
		Component slotName = Component.translatable(slotTranslationKey);
		return switch (view.state()) {
			case KNOWN -> Component.translatable(
				"command.ia.bodytemp.debug.slot",
				slotName,
				Component.translatable(view.type().displayTranslationKey()),
				view.count(),
				view.type().capacity(),
				formatMultiplier(view.warmthBonus())
			);
			case UNKNOWN, INVALID -> Component.translatable(
				"command.ia.bodytemp.debug.slot_unknown",
				slotName
			);
			case NONE -> Component.translatable("command.ia.bodytemp.debug.slot_none", slotName);
		};
	}

	private static String formatMultiplier(double value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
