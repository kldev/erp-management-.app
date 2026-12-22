import type { InvoiceStatus, TaxBasis } from "#/api/generated/models";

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

/** Why a rate is different from the usual one of Poland. */
export const TAX_BASIS_NAMES: Record<TaxBasis, string | null> = {
	domestic: null,
	intra_eu_supply: "intra-EU supply",
};
