import type { CustomerKind } from "#/api/generated/models";

export const CUSTOMER_KIND_NAMES: Record<CustomerKind, string> = {
	company: "Company",
	person: "Person",
};
