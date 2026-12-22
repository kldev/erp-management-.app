import type { VatNumberStatus } from "#/api/generated/models";

/** A result counts only on its day, so the last one may be older than "not checked". */
export const VAT_NUMBER_STATUS_NAMES: Record<VatNumberStatus, string> = {
	valid: "Valid today",
	invalid: "Not valid",
	not_checked: "Not checked today",
	not_needed: "Not needed",
};
