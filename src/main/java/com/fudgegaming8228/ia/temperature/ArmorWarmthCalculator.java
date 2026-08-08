package com.fudgegaming8228.ia.temperature;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.config.BodyTemperatureConfig;
import com.fudgegaming8228.ia.insulation.InsulationApi;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ArmorWarmthCalculator {
	private static final TagKey<Item> NETHERITE = tag("netherite_armor");
	private static final TagKey<Item> LEATHER = tag("leather_armor");
	private static final TagKey<Item> GOLD = tag("gold_armor");
	private static final TagKey<Item> DIAMOND = tag("diamond_armor");
	private static final TagKey<Item> IRON = tag("iron_armor");
	private static final TagKey<Item> CHAINMAIL = tag("chainmail_armor");

	private ArmorWarmthCalculator() {
	}

	public static double divisor(Player player) {
		return breakdown(player).finalDivisor();
	}

	public static WarmthBreakdown breakdown(Player player) {
		ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
		ItemStack chestplate = player.getItemBySlot(EquipmentSlot.CHEST);
		ItemStack leggings = player.getItemBySlot(EquipmentSlot.LEGS);
		ItemStack boots = player.getItemBySlot(EquipmentSlot.FEET);
		double helmetWeight = BodyTemperatureConfig.HELMET_WARMTH_WEIGHT.get();
		double chestWeight = BodyTemperatureConfig.CHESTPLATE_WARMTH_WEIGHT.get();
		double legsWeight = BodyTemperatureConfig.LEGGINGS_WARMTH_WEIGHT.get();
		double bootsWeight = BodyTemperatureConfig.BOOTS_WARMTH_WEIGHT.get();
		double totalWeight = helmetWeight + chestWeight + legsWeight + bootsWeight;
		if (totalWeight <= 0.0001) {
			helmetWeight = 0.15;
			chestWeight = 0.40;
			legsWeight = 0.30;
			bootsWeight = 0.15;
			totalWeight = 1.0;
		}
		double baseDivisor = BodyTemperatureCalculator.armorWarmthDivisor(
			multiplier(helmet),
			multiplier(chestplate),
			multiplier(leggings),
			multiplier(boots),
			helmetWeight / totalWeight,
			chestWeight / totalWeight,
			legsWeight / totalWeight,
			bootsWeight / totalWeight
		);
		InsulationApi.View helmetInsulation = InsulationApi.view(helmet);
		InsulationApi.View chestInsulation = InsulationApi.view(chestplate);
		InsulationApi.View legsInsulation = InsulationApi.view(leggings);
		InsulationApi.View bootsInsulation = InsulationApi.view(boots);
		double insulationBonus = safeBonus(helmet, helmetInsulation)
			+ safeBonus(chestplate, chestInsulation)
			+ safeBonus(leggings, legsInsulation)
			+ safeBonus(boots, bootsInsulation);
		return new WarmthBreakdown(
			baseDivisor,
			helmetInsulation,
			chestInsulation,
			legsInsulation,
			bootsInsulation,
			insulationBonus,
			BodyTemperatureCalculator.finalArmorWarmthDivisor(baseDivisor, insulationBonus)
		);
	}

	public static double multiplier(ItemStack stack) {
		if (stack.is(NETHERITE)) {
			return BodyTemperatureConfig.NETHERITE_WARMTH_DIVISOR.get();
		}
		if (stack.is(LEATHER)) {
			return BodyTemperatureConfig.LEATHER_WARMTH_DIVISOR.get();
		}
		if (stack.is(GOLD)) {
			return BodyTemperatureConfig.GOLD_WARMTH_DIVISOR.get();
		}
		if (stack.is(DIAMOND)) {
			return BodyTemperatureConfig.DIAMOND_WARMTH_DIVISOR.get();
		}
		if (stack.is(IRON)) {
			return BodyTemperatureConfig.IRON_WARMTH_DIVISOR.get();
		}
		if (stack.is(CHAINMAIL)) {
			return BodyTemperatureConfig.CHAINMAIL_WARMTH_DIVISOR.get();
		}
		return 1.0;
	}

	private static TagKey<Item> tag(String path) {
		return TagKey.create(
			Registries.ITEM,
			Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "body_temperature/" + path)
		);
	}

	private static double safeBonus(ItemStack stack, InsulationApi.View view) {
		return stack.is(InsulationApi.INSULATABLE_ARMOR) ? view.warmthBonus() : 0.0;
	}

	public record WarmthBreakdown(
		double baseDivisor,
		InsulationApi.View helmet,
		InsulationApi.View chestplate,
		InsulationApi.View leggings,
		InsulationApi.View boots,
		double insulationBonus,
		double finalDivisor
	) {
	}
}
