import type { MovementType } from "#/api/generated/models";

export const MOVEMENT_TYPE_NAMES: Record<MovementType, string> = {
	receipt: "Receipt",
	issue: "Issue",
	return: "Return",
	adjustment: "Adjustment",
};
