import type { InvoiceStatus } from "#/api/generated/models";

/** Overdue is a sent invoice whose due date has passed, not a status of its own. */
export type InvoiceState = InvoiceStatus | "overdue";

/** In the order in which an invoice goes through them. */
export const INVOICE_STATE_NAMES: Record<InvoiceState, string> = {
	draft: "Draft",
	sent: "Sent",
	overdue: "Overdue",
	paid: "Paid",
	cancelled: "Cancelled",
};
