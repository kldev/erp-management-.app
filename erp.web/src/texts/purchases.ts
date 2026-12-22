import type { PurchaseOrderStatus } from "#/api/generated/models";

/** In the order in which a purchase goes through them. */
export const PURCHASE_STATUS_NAMES: Record<PurchaseOrderStatus, string> = {
	draft: "Draft",
	submitted: "Submitted",
	approved: "Approved",
	received: "Received",
	cancelled: "Cancelled",
};
