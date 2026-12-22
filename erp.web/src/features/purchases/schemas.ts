import { z } from "zod";
import {
	type ChangePurchaseRequest,
	type CreatePurchaseRequest,
	Currency,
	type PreviewPurchaseRequest,
	PurchaseOrderStatus,
} from "#/api/generated/models";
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

/** A new purchase may start with the supplier from whose page it was opened. */
export const newPurchaseSearchSchema = z.object({
	supplierId: z.guid().optional().catch(undefined),
});

const contentSchema = z.object({
	supplierId: z.guid(),
	currency: z.enum(Currency),
	lines: z.array(
		z.object({
			productId: z.guid(),
			quantity: z.int(),
			unitCost: z.object({ amount: z.string(), currency: z.enum(Currency) }),
		}),
	),
}) satisfies z.ZodType<CreatePurchaseRequest>;

export const purchasePreviewSchema = contentSchema.pick({
	currency: true,
	lines: true,
}) satisfies z.ZodType<PreviewPurchaseRequest>;

export const createPurchaseSchema = z.object({
	/** It goes to a header of the API. */
	key: z.guid(),
	purchase: contentSchema,
});

export const changePurchaseSchema = z.object({
	id: purchaseIdSchema,
	change: contentSchema.extend({ version: z.int() }) satisfies z.ZodType<ChangePurchaseRequest>,
});
