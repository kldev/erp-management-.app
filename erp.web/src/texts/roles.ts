import type { Role } from "#/api/generated/models";

export const ROLE_NAMES: Record<Role, string> = {
	administrator: "Administrator",
	sales: "Sales",
	warehouse: "Warehouse",
	purchasing: "Purchasing",
	finance: "Finance",
	hr: "HR",
};

export const ROLE_HINTS: Record<Role, string> = {
	administrator: "Everything, including accounts",
	sales: "Customers and orders. Sees products and invoices",
	warehouse: "Products, stock and receiving purchases",
	purchasing: "Suppliers, purchases and their approval. Sees products",
	finance: "Invoices. Sees customers and orders",
	hr: "Nothing yet",
};

export function roleNames(roles: Role[]) {
	return roles.map((role) => ROLE_NAMES[role]).join(", ");
}
