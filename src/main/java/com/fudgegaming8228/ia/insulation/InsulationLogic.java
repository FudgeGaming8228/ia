package com.fudgegaming8228.ia.insulation;

import org.jspecify.annotations.Nullable;

public final class InsulationLogic {
	private InsulationLogic() {
	}

	public static Insertion insertion(
		@Nullable InsulationData current,
		InsulationType attemptedType,
		int cursorCount,
		int requestedAmount
	) {
		if (cursorCount <= 0 || requestedAmount <= 0) {
			return new Insertion(InsertionStatus.INVALID, 0, effectiveCount(current, attemptedType));
		}

		int currentCount = 0;
		if (current != null) {
			if (current.version() != InsulationData.CURRENT_VERSION) {
				return new Insertion(InsertionStatus.UNKNOWN_STORED_TYPE, 0, 0);
			}
			var currentType = InsulationTypes.byId(current.typeId());
			if (currentType.isEmpty()) {
				return new Insertion(InsertionStatus.UNKNOWN_STORED_TYPE, 0, 0);
			}
			if (!currentType.get().id().equals(attemptedType.id())) {
				return new Insertion(InsertionStatus.WRONG_TYPE, 0, effectiveCount(current, currentType.get()));
			}
			currentCount = effectiveCount(current, attemptedType);
		}

		int room = attemptedType.capacity() - currentCount;
		if (room <= 0) {
			return new Insertion(InsertionStatus.FULL, 0, attemptedType.capacity());
		}
		int inserted = Math.min(Math.min(cursorCount, requestedAmount), room);
		return new Insertion(InsertionStatus.SUCCESS, inserted, currentCount + inserted);
	}

	public static Removal removal(@Nullable InsulationData current) {
		if (current == null) {
			return new Removal(RemovalStatus.EMPTY, null, 0);
		}
		if (current.version() != InsulationData.CURRENT_VERSION) {
			return new Removal(RemovalStatus.UNKNOWN_STORED_TYPE, null, 0);
		}
		var type = InsulationTypes.byId(current.typeId());
		if (type.isEmpty()) {
			return new Removal(RemovalStatus.UNKNOWN_STORED_TYPE, null, 0);
		}
		int count = effectiveCount(current, type.get());
		if (count <= 0) {
			return new Removal(RemovalStatus.EMPTY, type.get(), 0);
		}
		return new Removal(RemovalStatus.SUCCESS, type.get(), count - 1);
	}

	public static int effectiveCount(@Nullable InsulationData data, InsulationType type) {
		if (data == null || !data.typeId().equals(type.id())) {
			return 0;
		}
		return Math.max(0, Math.min(type.capacity(), data.count()));
	}

	public enum InsertionStatus {
		SUCCESS,
		WRONG_TYPE,
		FULL,
		UNKNOWN_STORED_TYPE,
		INVALID
	}

	public enum RemovalStatus {
		SUCCESS,
		EMPTY,
		UNKNOWN_STORED_TYPE
	}

	public record Insertion(InsertionStatus status, int inserted, int newCount) {
		public boolean changed() {
			return this.status == InsertionStatus.SUCCESS && this.inserted > 0;
		}
	}

	public record Removal(RemovalStatus status, @Nullable InsulationType type, int newCount) {
		public boolean changed() {
			return this.status == RemovalStatus.SUCCESS && this.type != null;
		}
	}
}
