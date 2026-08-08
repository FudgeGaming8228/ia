package com.fudgegaming8228.ia.insulation;

import net.minecraft.world.inventory.ClickAction;
import org.jspecify.annotations.Nullable;

/**
 * Pure decision layer shared by every inventory mode. It contains no screen or
 * slot mutation, so survival and creative cannot drift into different capacity
 * or one-type-per-piece rules.
 */
public final class InsulationInteraction {
	private InsulationInteraction() {
	}

	public static boolean isMutablePlayerSlot(
		boolean menuValid,
		boolean active,
		boolean backedByPlayerInventory,
		boolean mayPickup,
		boolean mayModifyExistingStack
	) {
		return menuValid
			&& active
			&& backedByPlayerInventory
			&& mayPickup
			&& mayModifyExistingStack;
	}

	public static Plan decide(
		ClickAction clickAction,
		boolean cursorEmpty,
		@Nullable InsulationType cursorType,
		int cursorCount,
		boolean validArmorTarget,
		@Nullable InsulationData current
	) {
		if (!validArmorTarget) {
			return Plan.rejected(Decision.INVALID_TARGET);
		}

		if (clickAction == ClickAction.SECONDARY && cursorEmpty) {
			InsulationLogic.Removal removal = InsulationLogic.removal(current);
			return switch (removal.status()) {
				case SUCCESS -> new Plan(Decision.REMOVE_ONE, removal.type(), 1, removal.newCount());
				case EMPTY -> current == null
					? Plan.rejected(Decision.NOT_AN_INSULATION_INTERACTION)
					: Plan.rejected(Decision.INVALID_DATA);
				case UNKNOWN_STORED_TYPE -> Plan.rejected(Decision.INVALID_DATA);
			};
		}

		if (cursorEmpty || cursorType == null) {
			return Plan.rejected(Decision.NOT_AN_INSULATION_INTERACTION);
		}

		int requested = clickAction == ClickAction.PRIMARY ? cursorCount : 1;
		InsulationLogic.Insertion insertion = InsulationLogic.insertion(
			current,
			cursorType,
			cursorCount,
			requested
		);
		return switch (insertion.status()) {
			case SUCCESS -> new Plan(
				clickAction == ClickAction.PRIMARY ? Decision.INSERT_BULK : Decision.INSERT_ONE,
				cursorType,
				insertion.inserted(),
				insertion.newCount()
			);
			case WRONG_TYPE -> Plan.rejected(Decision.WRONG_TYPE);
			case FULL -> Plan.rejected(Decision.FULL);
			case UNKNOWN_STORED_TYPE, INVALID -> Plan.rejected(Decision.INVALID_DATA);
		};
	}

	public enum Decision {
		NOT_AN_INSULATION_INTERACTION(false, false),
		INSERT_BULK(true, true),
		INSERT_ONE(true, true),
		REMOVE_ONE(true, true),
		WRONG_TYPE(true, false),
		FULL(true, false),
		INVALID_TARGET(false, false),
		INVALID_DATA(true, false);

		private final boolean cancelsVanilla;
		private final boolean changesStacks;

		Decision(boolean cancelsVanilla, boolean changesStacks) {
			this.cancelsVanilla = cancelsVanilla;
			this.changesStacks = changesStacks;
		}

		public boolean cancelsVanilla() {
			return this.cancelsVanilla;
		}

		public boolean changesStacks() {
			return this.changesStacks;
		}
	}

	public record Plan(
		Decision decision,
		@Nullable InsulationType type,
		int amount,
		int resultCount
	) {
		private static Plan rejected(Decision decision) {
			return new Plan(decision, null, 0, 0);
		}
	}
}
