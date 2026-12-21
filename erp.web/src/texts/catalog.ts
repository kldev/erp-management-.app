import type { VatCategory } from "#/api/generated/models";

/** Without the rate: it depends on the country and the date. */
export const VAT_CATEGORY_NAMES: Record<VatCategory, string> = {
	standard: "Standard",
	reduced: "Reduced",
	super_reduced: "Super reduced",
	zero: "Zero",
};

export const STOCK_NAMES = { low: "Low" };

export const ACTIVE_NAMES = { active: "Active", inactive: "Inactive" };
