import type { CustomerKind } from "#/api/generated/models";

export const CUSTOMER_KIND_NAMES: Record<CustomerKind, string> = {
	company: "Company",
	person: "Person",
};

/** Inside a sentence. */
export const CUSTOMER_PART_NAMES = {
	address: "address",
	email: "e-mail",
	phone: "phone",
} as const;
