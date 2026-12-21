import { z } from "zod";
import { AccountStatus, Role } from "#/api/generated/models";
import { pageSchema } from "#/api/page";

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const accountFiltersSchema = z.object({
	// The router reads ?search=123 as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	status: z.enum(AccountStatus).optional().catch(undefined),
	role: z.enum(Role).optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type AccountFilters = z.infer<typeof accountFiltersSchema>;
