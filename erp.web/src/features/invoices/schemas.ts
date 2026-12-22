import { z } from "zod";
import { InvoiceStatus } from "#/api/generated/models";
import { pageSchema } from "#/api/page";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const invoiceIdSchema = z.guid();

/** What a person can do with an invoice that already exists. */
export const invoiceMoveSchema = z.object({
	id: invoiceIdSchema,
	move: z.enum(["send", "pay", "cancel"]),
	version: z.int(),
});

export type InvoiceMove = z.infer<typeof invoiceMoveSchema>["move"];

export const invoiceDeleteSchema = invoiceMoveSchema.omit({ move: true });

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const invoiceFiltersSchema = z.object({
	// The router reads the end of a number, ?search=00012, as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	status: z
		.enum({ ...InvoiceStatus, overdue: "overdue" })
		.optional()
		.catch(undefined),
	customerId: z.guid().optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type InvoiceFilters = z.infer<typeof invoiceFiltersSchema>;
