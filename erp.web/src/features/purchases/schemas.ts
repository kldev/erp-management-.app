import { z } from "zod";
import { PurchaseOrderStatus } from "#/api/generated/models";
import { pageSchema } from "#/api/page";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const purchaseIdSchema = z.guid();

export const purchaseMoveSchema = z.object({
	id: purchaseIdSchema,
	move: z.enum(["submit", "approve", "receive", "cancel"]),
	version: z.int(),
});

export type PurchaseMove = z.infer<typeof purchaseMoveSchema>["move"];

export const purchaseDeleteSchema = z.object({ id: purchaseIdSchema, version: z.int() });

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const purchaseFiltersSchema = z.object({
	// The router reads the end of a number, ?search=00012, as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	status: z.enum(PurchaseOrderStatus).optional().catch(undefined),
	supplierId: z.guid().optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type PurchaseFilters = z.infer<typeof purchaseFiltersSchema>;
