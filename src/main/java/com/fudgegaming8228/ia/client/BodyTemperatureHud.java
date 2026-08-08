package com.fudgegaming8228.ia.client;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.config.ClientBodyTemperatureConfig;
import java.util.Locale;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;

public final class BodyTemperatureHud {
	private static final Identifier LAYER =
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "body_temperature_hud");
	private static final int PANEL_WIDTH = 132;
	private static final int PANEL_HEIGHT = 36;
	private static final int BAR_WIDTH = 110;
	private static final int BAR_HEIGHT = 7;
	private static final int BORDER_COLOR = 0xFFE8EEF7;
	private static final int PANEL_COLOR = 0xC010141C;
	private static final int TEXT_COLOR = 0xFFF7FAFF;
	private static final int BAR_OUTLINE_COLOR = 0xFFB9C5D5;
	private static final int BAR_BACKGROUND_COLOR = 0xFF151A22;
	private static final int STATUS_COLOR = 0xFFE8EEF7;
	private static boolean listenerRegistered;

	private BodyTemperatureHud() {
	}

	public static synchronized void init() {
		if (listenerRegistered) {
			return;
		}
		listenerRegistered = true;
		AddGuiOverlayLayersEvent.BUS.addListener(BodyTemperatureHud::registerLayer);
	}

	private static void registerLayer(AddGuiOverlayLayersEvent event) {
		event.getLayeredDraw()
			.locateStack(ForgeLayeredDraw.POST_SLEEP_STACK)
			.orElseThrow(() -> new IllegalStateException(
				"Forge post-sleep HUD stack was not available while registering " + LAYER
			))
			.add(LAYER, BodyTemperatureHud::extract);
	}

	private static void extract(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
		Minecraft minecraft = Minecraft.getInstance();
		if (!ClientBodyTemperatureConfig.showBodyTemperatureHud()
			|| minecraft.gui.hud.isHidden()
			|| minecraft.level == null
			|| minecraft.player == null
			|| minecraft.player.isSpectator()) {
			return;
		}

		int x = Math.clamp(
			ClientBodyTemperatureConfig.hudOffsetX(),
			0,
			Math.max(0, graphics.guiWidth() - PANEL_WIDTH)
		);
		int y = Math.clamp(
			ClientBodyTemperatureConfig.hudOffsetY(),
			0,
			Math.max(0, graphics.guiHeight() - PANEL_HEIGHT)
		);
		boolean synchronizedWithServer = ClientBodyTemperatureState.hasServerState();
		double temperature = ClientBodyTemperatureState.displayedTemperatureF();
		Component title;
		Component status;
		if (synchronizedWithServer) {
			String formatted = ClientBodyTemperatureConfig.showDecimalTemperature()
				? String.format(Locale.ROOT, "%.1f", temperature)
				: String.format(Locale.ROOT, "%.0f", temperature);
			title = Component.translatable("hud.ia.body_temperature", formatted);
			status = status();
		} else {
			title = Component.translatable("hud.ia.body_temperature.unsynchronized");
			status = Component.translatable("hud.ia.body_temperature.status.syncing");
		}

		graphics.fill(x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, BORDER_COLOR);
		graphics.fill(x + 1, y + 1, x + PANEL_WIDTH - 1, y + PANEL_HEIGHT - 1, PANEL_COLOR);
		int contentX = x + 5;
		graphics.text(minecraft.font, title, contentX, y + 3, TEXT_COLOR, true);
		int barY = y + 15;
		graphics.fill(
			contentX - 1,
			barY - 1,
			contentX + BAR_WIDTH + 1,
			barY + BAR_HEIGHT + 1,
			BAR_OUTLINE_COLOR
		);
		graphics.fill(
			contentX,
			barY,
			contentX + BAR_WIDTH,
			barY + BAR_HEIGHT,
			BAR_BACKGROUND_COLOR
		);
		double minimum = ClientBodyTemperatureState.minimumTemperatureF();
		double normal = ClientBodyTemperatureState.normalTemperatureF();
		if (synchronizedWithServer) {
			double fraction = (temperature - minimum) / Math.max(0.001, normal - minimum);
			int fillWidth = (int)Math.round(Math.clamp(fraction, 0.0, 1.0) * BAR_WIDTH);
			if (fillWidth > 0) {
				graphics.fill(
					contentX,
					barY,
					contentX + Math.max(1, fillWidth),
					barY + BAR_HEIGHT,
					temperatureColor(temperature)
				);
			}
		}
		drawMarker(
			graphics,
			contentX,
			barY,
			minimum,
			normal,
			ClientBodyTemperatureState.frozenThresholdF(),
			0xFFE8F7FF
		);
		drawMarker(
			graphics,
			contentX,
			barY,
			minimum,
			normal,
			ClientBodyTemperatureState.damageThresholdF(),
			0xFFFFD76B
		);
		drawMarker(graphics, contentX, barY, minimum, normal, 0.0, 0xFFFF7777);
		if (!synchronizedWithServer || ClientBodyTemperatureConfig.showTemperatureStatus()) {
			graphics.text(minecraft.font, status, contentX, y + 25, STATUS_COLOR, true);
		}
	}

	private static void drawMarker(
		GuiGraphicsExtractor graphics,
		int x,
		int y,
		double minimum,
		double normal,
		double value,
		int color
	) {
		int marker = x + (int)Math.round(Math.clamp((value - minimum) / Math.max(0.001, normal - minimum), 0.0, 1.0) * BAR_WIDTH);
		graphics.fill(marker, y - 1, marker + 1, y + BAR_HEIGHT + 1, color);
	}

	private static Component status() {
		if (ClientBodyTemperatureState.powderSnow()) {
			return Component.translatable("hud.ia.body_temperature.status.powder_snow");
		}
		if (ClientWinterState.blizzardActive()) {
			return Component.translatable("hud.ia.body_temperature.status.blizzard");
		}
		return switch (ClientBodyTemperatureState.trend()) {
			case -1 -> Component.translatable("hud.ia.body_temperature.status.cooling");
			case 1 -> Component.translatable("hud.ia.body_temperature.status.warming");
			default -> Component.translatable("hud.ia.body_temperature.status.stable");
		};
	}

	private static int temperatureColor(double temperature) {
		if (temperature > 60.0) {
			return 0xFFE8E1CF;
		}
		if (temperature > 30.0) {
			return 0xFF9FE7F5;
		}
		if (temperature > 10.0) {
			return 0xFF4D9EFF;
		}
		if (temperature > 0.0) {
			return 0xFF2455B8;
		}
		return 0xFF152A78;
	}
}
