import type { AccountStatus } from "#/api/generated/models";

export const ACCOUNT_STATUS_NAMES: Record<AccountStatus, string> = {
	active: "Active",
	blocked: "Blocked",
};
