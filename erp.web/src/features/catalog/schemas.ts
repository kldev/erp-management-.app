import { z } from "zod";
import type { CreateCategoryRequest, RenameCategoryRequest } from "#/api/generated/models";
import { pageSchema } from "#/api/page";
import { refusalText } from "#/texts/refusals";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const catalogIdSchema = z.guid();

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const productFiltersSchema = z.object({
	// The router reads ?search=123 as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	category: z.guid().optional().catch(undefined),
	status: z.enum(["active", "inactive"]).optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type ProductFilters = z.infer<typeof productFiltersSchema>;

/** Only presence. Everything else, e.g. the length, is up to the API. */
export const categorySchema = z.object({
	name: z.string().trim().min(1, refusalText("general.required")),
}) satisfies z.ZodType<CreateCategoryRequest>;

export const categoryChangeSchema = categorySchema.extend({
	version: z.int(),
}) satisfies z.ZodType<RenameCategoryRequest>;

/** The same for a category and a product. */
export const activeChangeSchema = z.object({ active: z.boolean(), version: z.int() });

export type ActiveChange = z.infer<typeof activeChangeSchema>;
