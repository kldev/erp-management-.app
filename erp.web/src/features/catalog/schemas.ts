import { z } from "zod";
import type { CreateCategoryRequest, RenameCategoryRequest } from "#/api/generated/models";
import { refusalText } from "#/texts/refusals";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const catalogIdSchema = z.guid();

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
