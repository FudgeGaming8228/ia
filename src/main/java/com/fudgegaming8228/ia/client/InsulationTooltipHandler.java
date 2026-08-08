package com.fudgegaming8228.ia.client;

import com.fudgegaming8228.ia.insulation.InsulationApi;
import com.fudgegaming8228.ia.insulation.InsulationType;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;

public final class InsulationTooltipHandler {
	private InsulationTooltipHandler() {
	}

	public static void init() {
		ItemTooltipEvent.BUS.addListener(InsulationTooltipHandler::appendTooltip);
	}

	private static void appendTooltip(ItemTooltipEvent event) {
		var stack = event.getItemStack();
		var material = InsulationApi.definitionForMaterial(stack);
		if (material.isPresent()) {
			appendMaterialTooltip(event, material.get());
		}
		if (!stack.is(InsulationApi.INSULATABLE_ARMOR)) {
			return;
		}

		var view = InsulationApi.view(stack);
		switch (view.state()) {
			case NONE -> event.getToolTip().add(
				Component.translatable("tooltip.ia.insulation.none").withStyle(ChatFormatting.GRAY)
			);
			case KNOWN -> event.getToolTip().add(
				Component.translatable(
					"tooltip.ia.insulation.installed",
					Component.translatable(view.type().displayTranslationKey()),
					view.count(),
					view.type().capacity(),
					formatWarmth(view.warmthBonus())
				).withStyle(view.type().formatting())
			);
			case UNKNOWN, INVALID -> event.getToolTip().add(
				Component.translatable("tooltip.ia.insulation.unknown").withStyle(ChatFormatting.DARK_RED)
			);
		}
	}

	private static void appendMaterialTooltip(ItemTooltipEvent event, InsulationType type) {
		event.getToolTip().add(
			Component.translatable("tooltip.ia.insulation.material.tier", type.tier())
				.withStyle(type.formatting())
		);
		event.getToolTip().add(
			Component.translatable(
				"tooltip.ia.insulation.material.warmth",
				formatWarmth(type.warmthPerUnit())
			).withStyle(ChatFormatting.GRAY)
		);
		event.getToolTip().add(
			Component.translatable(
				"tooltip.ia.insulation.material.capacity",
				type.capacity(),
				formatWarmth(type.maximumWarmth())
			).withStyle(ChatFormatting.GRAY)
		);
		if (type.tier() == 3) {
			event.getToolTip().add(
				Component.translatable("tooltip.ia.insulation.material.placeholder")
					.withStyle(ChatFormatting.DARK_GRAY)
			);
		}
		event.getToolTip().add(
			Component.translatable("tooltip.ia.insulation.material.use_insert")
				.withStyle(ChatFormatting.DARK_GRAY)
		);
		if (event.getFlags().isAdvanced()) {
			event.getToolTip().add(
				Component.translatable("tooltip.ia.insulation.material.use_remove")
					.withStyle(ChatFormatting.DARK_GRAY)
			);
		}
	}

	private static String formatWarmth(double value) {
		return String.format(Locale.ROOT, "%.2f", value);
	}
}
