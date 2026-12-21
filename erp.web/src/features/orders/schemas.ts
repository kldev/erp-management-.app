import { z } from "zod";
import { OrderStatus } from "#/api/generated/models";
import { pageSchema } from "#/api/page";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const orderIdSchema = z.guid();

/** What a person can do with an order that already exists. */
export const orderMoveSchema = z.object({
	id: orderIdSchema,
	move: z.enum(["ship", "deliver", "cancel"]),
	version: z.int(),
});

export type OrderMove = z.infer<typeof orderMoveSchema>["move"];

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const orderFiltersSchema = z.object({
	// The router reads the end of a number, ?search=00012, as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	status: z.enum(OrderStatus).optional().catch(undefined),
	customerId: z.guid().optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type OrderFilters = z.infer<typeof orderFiltersSchema>;
