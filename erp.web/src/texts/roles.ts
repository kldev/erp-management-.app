import type { Role } from "#/api/generated/models";

export const ROLE_NAMES: Record<Role, string> = {
	administrator: "Administrator",
	sales: "Sales",
	warehouse: "Warehouse",
	purchasing: "Purchasing",
	finance: "Finance",
	hr: "HR",
};

export function roleNames(roles: Role[]) {
	return roles.map((role) => ROLE_NAMES[role]).join(", ");
}
