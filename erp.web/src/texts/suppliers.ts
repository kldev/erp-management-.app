/** What changes on its own, inside a sentence. */
export const SUPPLIER_PART_NAMES = {
	details: "details",
	address: "address",
	email: "e-mail",
	phone: "phone",
} as const;

export type SupplierPart = keyof typeof SUPPLIER_PART_NAMES;

export const SUPPLIER_PART_CHANGED: Record<SupplierPart, string> = {
	details: "The details have been changed.",
	address: "The address has been changed.",
	email: "The e-mail has been changed.",
	phone: "The phone has been changed.",
};
