package com.fudgegaming8228.ia.command;

import com.fudgegaming8228.ia.config.WinterConfig;
import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import com.fudgegaming8228.ia.temperature.BodyTemperatureCalculator;
import com.fudgegaming8228.ia.winter.SnowAccumulationManager;
import com.fudgegaming8228.ia.winter.WinterAtmosphere;
import com.fudgegaming8228.ia.winter.WinterProgressionManager;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;

public final class WinterCommands {
	private WinterCommands() {
	}

	public static void init() {
		RegisterCommandsEvent.BUS.addListener(WinterCommands::register);
	}

	private static void register(RegisterCommandsEvent event) {
		event.getDispatcher().register(
			Commands.literal("winter")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("status").executes(context -> status(context.getSource())))
				.then(
					Commands.literal("setprogress")
						.then(
							Commands.argument("progress", DoubleArgumentType.doubleArg(0.0, 1.0))
								.executes(context -> setProgress(
									context.getSource(),
									DoubleArgumentType.getDouble(context, "progress")
								))
						)
				)
				.then(
					Commands.literal("setstage")
						.then(
							Commands.argument("stage", IntegerArgumentType.integer(0, 7))
								.executes(context -> setStage(
									context.getSource(),
									IntegerArgumentType.getInteger(context, "stage")
								))
						)
				)
				.then(
					Commands.literal("addtime")
						.then(
							Commands.argument("minutes", DoubleArgumentType.doubleArg(-1_000_000.0, 1_000_000.0))
								.executes(context -> addTime(
									context.getSource(),
									DoubleArgumentType.getDouble(context, "minutes")
								))
						)
				)
				.then(
					Commands.literal("pause")
						.then(
							Commands.argument("paused", BoolArgumentType.bool())
								.executes(context -> pause(
									context.getSource(),
									BoolArgumentType.getBool(context, "paused")
								))
						)
				)
				.then(
					Commands.literal("blizzard")
						.then(Commands.literal("status").executes(context -> blizzardStatus(context.getSource())))
						.then(
							Commands.literal("start")
								.executes(context -> startBlizzard(context.getSource(), 180))
								.then(
									Commands.argument("peakSeconds", IntegerArgumentType.integer(1, 3600))
										.executes(context -> startBlizzard(
											context.getSource(),
											IntegerArgumentType.getInteger(context, "peakSeconds")
										))
								)
						)
						.then(
							Commands.literal("stop")
								.executes(context -> stopBlizzard(context.getSource(), false))
								.then(
									Commands.literal("immediate")
										.executes(context -> stopBlizzard(context.getSource(), true))
								)
						)
				)
				.then(
					Commands.literal("accumulation")
						.then(Commands.literal("status").executes(context -> accumulationStatus(context.getSource())))
						.then(
							Commands.literal("pause")
								.then(
									Commands.argument("paused", BoolArgumentType.bool())
										.executes(context -> pauseAccumulation(
											context.getSource(),
											BoolArgumentType.getBool(context, "paused")
										))
								)
						)
				)
				.then(Commands.literal("reset").executes(context -> reset(context.getSource())))
		);
	}

	private static int status(CommandSourceStack source) {
		WinterProgressionManager.Status status = WinterProgressionManager.status(source.getServer());
		String remaining = status.weatherTicksRemaining() == Integer.MAX_VALUE
			? "permanent"
			: formatTicks(status.weatherTicksRemaining());
		String message = String.format(
			Locale.ROOT,
			"Winter: elapsed %s / %s (%5.1f%%), Stage %d - %s, paused=%s, advancing=%s, snowing=%s, constant=%s, weather remaining=%s, blizzard=%s/%s intensity=%.3f next=%s",
			formatTicks(status.activeTicks()),
			formatTicks(status.totalTicks()),
			status.progress() * 100.0,
			status.stage().index(),
			status.stage().displayName(),
			status.administrativelyPaused(),
			status.advancing(),
			status.snowing(),
			status.constantSnow(),
			remaining,
			status.blizzardPhase().active() ? (status.blizzardManual() ? "manual" : "natural") : "inactive",
			status.blizzardPhase().name().toLowerCase(Locale.ROOT),
			status.blizzardIntensity(),
			formatTicks(status.nextNaturalBlizzardTicks())
		);
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static int setProgress(CommandSourceStack source, double progress) {
		WinterProgressionManager.setProgress(source.getServer(), progress);
		WinterProgressionManager.Status status = WinterProgressionManager.status(source.getServer());
		source.sendSuccess(
			() -> Component.literal(String.format(
				Locale.ROOT,
				"Winter progress set to %.3f (Stage %d - %s).",
				status.progress(),
				status.stage().index(),
				status.stage().displayName()
			)),
			true
		);
		return 1;
	}

	private static int setStage(CommandSourceStack source, int stage) {
		WinterProgressionManager.setStage(source.getServer(), stage);
		WinterProgressionManager.Status status = WinterProgressionManager.status(source.getServer());
		source.sendSuccess(
			() -> Component.literal("Winter moved to Stage " + status.stage().index() + " - " + status.stage().displayName() + "."),
			true
		);
		return 1;
	}

	private static int addTime(CommandSourceStack source, double minutes) {
		WinterProgressionManager.addMinutes(source.getServer(), minutes);
		WinterProgressionManager.Status status = WinterProgressionManager.status(source.getServer());
		source.sendSuccess(
			() -> Component.literal(String.format(
				Locale.ROOT,
				"Adjusted winter by %+.2f minutes. Elapsed: %s (%5.1f%%).",
				minutes,
				formatTicks(status.activeTicks()),
				status.progress() * 100.0
			)),
			true
		);
		return 1;
	}

	private static int pause(CommandSourceStack source, boolean paused) {
		WinterProgressionManager.setPaused(source.getServer(), paused);
		source.sendSuccess(
			() -> Component.literal("Winter automatic progression is now " + (paused ? "paused." : "running.")),
			true
		);
		return 1;
	}

	private static int reset(CommandSourceStack source) {
		WinterProgressionManager.reset(source.getServer());
		source.sendSuccess(
			() -> Component.literal(
				"Winter reset to zero: Stage 0, clear weather, unpaused, first snowfall newly scheduled."
			),
			true
		);
		return 1;
	}

	private static int blizzardStatus(CommandSourceStack source) {
		WinterProgressionManager.Status status = WinterProgressionManager.status(source.getServer());
		double normalTarget = BodyTemperatureCalculator.outdoorTarget(
			status.progress(),
			BodyTemperatureConfig.normalTemperature(),
			BodyTemperatureConfig.FINAL_OUTDOOR_TARGET_F.get(),
			BodyTemperatureConfig.OUTDOOR_TARGET_EXPONENT.get()
		);
		double adjusted = WinterAtmosphere.blizzardAdjustedOutdoorTarget(normalTarget, status.blizzardIntensity());
		String message = String.format(
			Locale.ROOT,
			"Blizzard: active=%s type=%s phase=%s intensity=%.3f phaseRemaining=%s nextNatural=%s wind=%.1fdeg stage=%d density=%.2f accumulation=%.2f depthCap=%d outdoorTarget=%.2f°F",
			status.blizzardPhase().active(),
			status.blizzardManual() ? "manual" : "natural",
			status.blizzardPhase().name().toLowerCase(Locale.ROOT),
			status.blizzardIntensity(),
			formatTicks(status.blizzardPhaseTicksRemaining()),
			formatTicks(status.nextNaturalBlizzardTicks()),
			Math.toDegrees(status.windAngleRadians()),
			status.stage().index(),
			status.snowDensity(),
			status.accumulationMultiplier(),
			status.depthCap(),
			adjusted
		);
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static int startBlizzard(CommandSourceStack source, int peakSeconds) {
		boolean started = WinterProgressionManager.startBlizzard(
			source.getServer(),
			Math.multiplyExact(peakSeconds, 20)
		);
		source.sendSuccess(
			() -> Component.literal(
				started
					? "Manual blizzard ramp-in started with " + peakSeconds + " seconds at peak."
					: "A blizzard is already active; its persisted phase was not restarted."
			),
			true
		);
		return started ? 1 : 0;
	}

	private static int stopBlizzard(CommandSourceStack source, boolean immediate) {
		WinterProgressionManager.stopBlizzard(source.getServer(), immediate);
		source.sendSuccess(
			() -> Component.literal(immediate ? "Blizzard stopped immediately." : "Blizzard ramp-out started."),
			true
		);
		return 1;
	}

	private static int accumulationStatus(CommandSourceStack source) {
		var data = WinterProgressionManager.getData(source.getServer());
		SnowAccumulationManager.Status status = SnowAccumulationManager.status(source.getServer(), data);
		String message = String.format(
			Locale.ROOT,
			"Accumulation: enabled=%s paused=%s stageMultiplier=%.2f effectiveMultiplier=%.2f attempts/s/player=%.2f tickCap=%d radius=%d chunks stageDepth=%d blizzardExtra=%d lastSecond attempts=%d placed=%d rejected[unloaded=%d exposure=%d unsafe=%d]",
			status.enabled(),
			status.paused(),
			status.stageMultiplier(),
			status.effectiveMultiplier(),
			status.attemptsPerSecond(),
			status.globalTickCap(),
			status.radiusChunks(),
			status.stageDepthCap(),
			status.blizzardDepthAllowance(),
			status.attemptsLastSecond(),
			status.placementsLastSecond(),
			status.unloadedRejections(),
			status.exposureRejections(),
			status.unsafeRejections()
		);
		source.sendSuccess(() -> Component.literal(message), false);
		return 1;
	}

	private static int pauseAccumulation(CommandSourceStack source, boolean paused) {
		WinterProgressionManager.setAccumulationPaused(source.getServer(), paused);
		source.sendSuccess(
			() -> Component.literal("Physical snow accumulation is now " + (paused ? "paused." : "running.")),
			true
		);
		return 1;
	}

	private static String formatTicks(long ticks) {
		long totalSeconds = Math.max(0L, ticks) / 20L;
		long hours = totalSeconds / 3600L;
		long minutes = totalSeconds % 3600L / 60L;
		long seconds = totalSeconds % 60L;
		return String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds);
	}
}
