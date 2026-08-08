package com.fudgegaming8228.ia.insulation;

import com.fudgegaming8228.ia.IaMod;
import com.fudgegaming8228.ia.registry.ModDataComponents;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class InsulationApi {
	public static final TagKey<Item> INSULATABLE_ARMOR = TagKey.create(
		Registries.ITEM,
		Identifier.fromNamespaceAndPath(IaMod.MOD_ID, "insulatable_armor")
	);
	private static final Set<String> WARNED_INVALID_DATA = ConcurrentHashMap.newKeySet();

	private InsulationApi() {
	}

	public static Optional<InsulationType> definitionForMaterial(ItemStack stack) {
		if (stack.isEmpty()) {
			return Optional.empty();
		}
		return InsulationTypes.byMaterialItem(BuiltInRegistries.ITEM.getKey(stack.getItem()));
	}

	public static Optional<InsulationData> storedData(ItemStack stack) {
		if (stack.isEmpty()) {
			return Optional.empty();
		}
		return Optional.ofNullable(stack.get(ModDataComponents.INSULATION.get()));
	}

	public static boolean hasStoredData(ItemStack stack) {
		return !stack.isEmpty() && stack.has(ModDataComponents.INSULATION.get());
	}

	public static View view(ItemStack stack) {
		InsulationData data = storedData(stack).orElse(null);
		if (data == null) {
			return View.none();
		}
		if (data.version() != InsulationData.CURRENT_VERSION) {
			warnOnce(
				"version:" + data.version(),
				"Unsupported insulation data version " + data.version() + " was preserved without granting warmth"
			);
			return View.invalid(data);
		}
		Optional<InsulationType> definition = InsulationTypes.byId(data.typeId());
		if (definition.isEmpty()) {
			warnOnce("unknown:" + data.typeId(), "Unknown insulation type " + data.typeId() + " was found on an ItemStack");
			return View.unknown(data);
		}
		InsulationType type = definition.get();
		int count = InsulationLogic.effectiveCount(data, type);
		if (data.count() != count) {
			warnOnce(
				"count:" + data.typeId() + ":" + data.count(),
				"Invalid insulation count " + data.count() + " for " + data.typeId()
					+ "; gameplay uses the safe value " + count
			);
		}
		if (count <= 0) {
			return View.none();
		}
		double bonus = count * type.warmthPerUnit();
		if (!Double.isFinite(bonus) || bonus < 0.0) {
			warnOnce("warmth:" + data.typeId(), "Non-finite insulation warmth was rejected for " + data.typeId());
			return View.invalid(data);
		}
		return View.known(data, type, count, bonus);
	}

	public static double warmthBonus(ItemStack stack) {
		if (stack.isEmpty() || !stack.is(INSULATABLE_ARMOR)) {
			return 0.0;
		}
		return view(stack).warmthBonus();
	}

	public static void set(ItemStack stack, InsulationType type, int count) {
		if (stack.isEmpty()) {
			return;
		}
		int safeCount = Math.max(0, Math.min(type.capacity(), count));
		if (safeCount == 0) {
			stack.remove(ModDataComponents.INSULATION.get());
		} else {
			stack.set(ModDataComponents.INSULATION.get(), InsulationData.of(type, safeCount));
		}
	}

	public static Optional<ItemStack> canonicalMaterial(InsulationType type) {
		Item item = BuiltInRegistries.ITEM.getValue(type.materialItemId());
		if (item == null || BuiltInRegistries.ITEM.getKey(item).equals(Identifier.withDefaultNamespace("air"))) {
			warnOnce("material:" + type.id(), "Insulation material item " + type.materialItemId() + " is not registered");
			return Optional.empty();
		}
		return Optional.of(new ItemStack(item));
	}

	private static void warnOnce(String key, String message) {
		if (WARNED_INVALID_DATA.add(key)) {
			IaMod.LOGGER.warn(message);
		}
	}

	public enum ViewState {
		NONE,
		KNOWN,
		UNKNOWN,
		INVALID
	}

	public record View(
		ViewState state,
		@Nullable InsulationData stored,
		@Nullable InsulationType type,
		int count,
		double warmthBonus
	) {
		public static View none() {
			return new View(ViewState.NONE, null, null, 0, 0.0);
		}

		public static View known(InsulationData stored, InsulationType type, int count, double bonus) {
			return new View(ViewState.KNOWN, stored, type, count, bonus);
		}

		public static View unknown(InsulationData stored) {
			return new View(ViewState.UNKNOWN, stored, null, 0, 0.0);
		}

		public static View invalid(InsulationData stored) {
			return new View(ViewState.INVALID, stored, null, 0, 0.0);
		}
	}
}
