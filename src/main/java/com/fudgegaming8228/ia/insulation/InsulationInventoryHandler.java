package com.fudgegaming8228.ia.insulation;

import com.fudgegaming8228.ia.IaMod;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemStackedOnOtherEvent;
import net.minecraftforge.fml.loading.FMLEnvironment;

public final class InsulationInventoryHandler {
	private static final AtomicBoolean REGISTERED = new AtomicBoolean();
	private static final AtomicBoolean FIRST_EVENT_LOGGED = new AtomicBoolean();
	private static final AtomicBoolean FIRST_RESULT_LOGGED = new AtomicBoolean();

	private InsulationInventoryHandler() {
	}

	public static void init() {
		if (REGISTERED.compareAndSet(false, true)) {
			ItemStackedOnOtherEvent.BUS.addListener(
				(Predicate<ItemStackedOnOtherEvent>)InsulationInventoryHandler::handle
			);
			IaMod.LOGGER.info("[IA] Insulation ItemStackedOnOtherEvent listener registered");
		}
	}

	private static boolean handle(ItemStackedOnOtherEvent event) {
		Player player = event.getPlayer();
		Slot slot = event.getSlot();
		ItemStack target = event.getStackedOnItem();
		ItemStack carried = event.getCarriedItem();
		AbstractContainerMenu menu = player.containerMenu;
		boolean playerOwned = isMutablePlayerInventorySlot(player, menu, slot);
		boolean insulatable = !target.isEmpty() && target.is(InsulationApi.INSULATABLE_ARMOR);
		Optional<InsulationType> attemptedType = InsulationApi.definitionForMaterial(carried);
		InsulationData current = InsulationApi.storedData(target).orElse(null);
		logFirstEvent(event, menu, playerOwned, insulatable, attemptedType);

		InsulationInteraction.Plan plan = InsulationInteraction.decide(
			event.getClickAction(),
			carried.isEmpty(),
			attemptedType.orElse(null),
			carried.getCount(),
			playerOwned && insulatable,
			current
		);
		if (!plan.decision().cancelsVanilla()) {
			logFirstResult(player, plan);
			return false;
		}

		switch (plan.decision()) {
			case INSERT_BULK, INSERT_ONE -> insert(event, target, carried, plan);
			case REMOVE_ONE -> removeOne(event, target, plan);
			case WRONG_TYPE -> feedback(player, "message.ia.insulation.wrong_type", SoundEvents.VILLAGER_NO);
			case FULL -> feedback(player, "message.ia.insulation.full", SoundEvents.VILLAGER_NO);
			case INVALID_DATA -> InsulationApi.view(target);
			case INVALID_TARGET, NOT_AN_INSULATION_INTERACTION -> {
				// These decisions deliberately allow vanilla handling.
			}
		}
		logFirstResult(player, plan);
		return true;
	}

	public static boolean isMutablePlayerInventorySlot(
		Player player,
		AbstractContainerMenu menu,
		Slot slot
	) {
		/*
		 * InventoryMenu armor slots, normal inventory/hotbar slots, player
		 * sections embedded in other menus, and creative inventory wrappers are
		 * all backed by the player's Inventory. Storage and output slots are not.
		 */
		return InsulationInteraction.isMutablePlayerSlot(
			menu != null && menu.stillValid(player),
			slot.isActive(),
			slot.container == player.getInventory(),
			slot.mayPickup(player),
			slot.allowModification(player)
		);
	}

	private static void insert(
		ItemStackedOnOtherEvent event,
		ItemStack target,
		ItemStack carried,
		InsulationInteraction.Plan plan
	) {
		ItemStack updatedArmor = target.copy();
		InsulationApi.set(updatedArmor, plan.type(), plan.resultCount());
		ItemStack updatedCarried = carried.copy();
		updatedCarried.shrink(plan.amount());
		event.getSlot().setByPlayer(updatedArmor, target);
		event.getCarriedSlotAccess().set(updatedCarried.isEmpty() ? ItemStack.EMPTY : updatedCarried);
		synchronize(event.getPlayer(), event.getSlot());
		feedback(event.getPlayer(), null, SoundEvents.WOOL_PLACE);
	}

	private static void removeOne(
		ItemStackedOnOtherEvent event,
		ItemStack target,
		InsulationInteraction.Plan plan
	) {
		ItemStack updatedArmor = target.copy();
		InsulationApi.set(updatedArmor, plan.type(), plan.resultCount());
		ItemStack returned = InsulationApi.canonicalMaterial(plan.type()).orElse(ItemStack.EMPTY);
		if (returned.isEmpty()) {
			return;
		}
		event.getSlot().setByPlayer(updatedArmor, target);
		event.getCarriedSlotAccess().set(returned);
		synchronize(event.getPlayer(), event.getSlot());
		feedback(event.getPlayer(), null, SoundEvents.ITEM_PICKUP);
	}

	private static void synchronize(Player player, Slot slot) {
		slot.setChanged();
		/*
		 * CreativeModeInventoryScreen installs a listener on inventoryMenu;
		 * broadcasting it uses Minecraft's ServerboundSetCreativeModeSlotPacket
		 * path. Ordinary menus continue to use their normal container-click
		 * packet and authoritative server-side broadcast.
		 */
		player.inventoryMenu.broadcastChanges();
		if (player.containerMenu != player.inventoryMenu) {
			player.containerMenu.broadcastChanges();
		}
	}

	private static void logFirstEvent(
		ItemStackedOnOtherEvent event,
		AbstractContainerMenu menu,
		boolean playerOwned,
		boolean insulatable,
		Optional<InsulationType> attemptedType
	) {
		if (!FIRST_EVENT_LOGGED.compareAndSet(false, true)) {
			return;
		}
		Player player = event.getPlayer();
		Slot slot = event.getSlot();
		ItemStack carried = event.getCarriedItem();
		ItemStack target = event.getStackedOnItem();
		IaMod.LOGGER.info(
			"[IA] First insulation stack event: side={}, dist={}, mode={}, menu={}, action={}, "
				+ "carried={} x{}, target={}, slot={}, container={}, playerOwned={}, "
				+ "insulatable={}, insulationType={}",
			logicalSide(player),
			FMLEnvironment.dist,
			gameMode(player),
			menu == null ? "null" : menu.getClass().getSimpleName(),
			event.getClickAction(),
			itemId(carried),
			carried.getCount(),
			itemId(target),
			slot.index,
			slot.container.getClass().getSimpleName(),
			playerOwned,
			insulatable,
			attemptedType.map(type -> type.id().toString()).orElse("none")
		);
	}

	private static void logFirstResult(Player player, InsulationInteraction.Plan plan) {
		// Survival/adventure is authoritative on the server; creative fires only on the client.
		if (player.level().isClientSide() && !player.hasInfiniteMaterials()) {
			return;
		}
		if (!FIRST_RESULT_LOGGED.compareAndSet(false, true)) {
			return;
		}
		if (plan.decision().changesStacks()) {
			IaMod.LOGGER.info(
				"[IA] First insulation interaction accepted: action={}, side={}, type={}, amount={}, resultCount={}",
				plan.decision(),
				logicalSide(player),
				plan.type() == null ? "none" : plan.type().id(),
				plan.amount(),
				plan.resultCount()
			);
		} else {
			IaMod.LOGGER.info(
				"[IA] First insulation interaction rejected: reason={}, side={}",
				plan.decision(),
				logicalSide(player)
			);
		}
	}

	private static String itemId(ItemStack stack) {
		return stack.isEmpty() ? "minecraft:air" : BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
	}

	private static String logicalSide(Player player) {
		return player.level().isClientSide() ? "CLIENT" : "SERVER";
	}

	private static String gameMode(Player player) {
		if (player.isSpectator()) {
			return "SPECTATOR";
		}
		if (player.hasInfiniteMaterials()) {
			return "CREATIVE";
		}
		return player.getAbilities().mayBuild ? "SURVIVAL" : "ADVENTURE";
	}

	private static void feedback(Player player, String messageKey, net.minecraft.sounds.SoundEvent sound) {
		// Survival clicks are handled on both logical sides; the server supplies feedback.
		// Forge's creative screen hook is client-only, so creative feedback is local.
		if (player.level().isClientSide() && !player.hasInfiniteMaterials()) {
			return;
		}
		player.playSound(sound, 0.45F, 1.15F);
		if (messageKey != null) {
			player.sendOverlayMessage(Component.translatable(messageKey));
		}
	}
}
