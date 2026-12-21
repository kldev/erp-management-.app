import type { CustomerKind } from "#/api/generated/models";

export const CUSTOMER_KIND_NAMES: Record<CustomerKind, string> = {
	company: "Company",
	person: "Person",
};

/** What changes on its own, inside a sentence. */
export const CUSTOMER_PART_NAMES = {
	details: "details",
	address: "address",
	email: "e-mail",
	phone: "phone",
} as const;

export type CustomerPart = keyof typeof CUSTOMER_PART_NAMES;

export const CUSTOMER_PART_CHANGED: Record<CustomerPart, string> = {
	details: "The details have been changed.",
	address: "The address has been changed.",
	email: "The e-mail has been changed.",
	phone: "The phone has been changed.",
};
