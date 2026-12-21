import { z } from "zod";
import { CustomerKind } from "#/api/generated/models";
import { pageSchema } from "#/api/page";

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const customerFiltersSchema = z.object({
	// The router reads a tax number, ?search=1234563218, as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	kind: z.enum(CustomerKind).optional().catch(undefined),
	status: z.enum(["active", "inactive"]).optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type CustomerFilters = z.infer<typeof customerFiltersSchema>;
