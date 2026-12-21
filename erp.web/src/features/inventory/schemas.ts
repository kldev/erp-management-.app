import { z } from "zod";
import type { AdjustStockRequest } from "#/api/generated/models";
import { pageSchema } from "#/api/page";
import { catalogIdSchema } from "#/features/catalog/schemas";
import { refusalText } from "#/texts/refusals";

/** The page of movements, kept in the address of the product. */
export const movementsPageSchema = z.object({ page: pageSchema.catch(undefined) });

export const movementsSchema = movementsPageSchema.extend({ productId: catalogIdSchema });

/** The API reads a 32-bit number, and of a bigger one it does not say which field was wrong. */
const MAX_NUMBER = 2_147_483_647;

/** The number a person means, or nothing when it is not a whole number. */
export function readChange(typed: string) {
	// Copied from the list of movements it may have a real minus.
	const text = typed.trim().replace("−", "-");
	return /^[+-]?\d+$/.test(text) ? Number(text) : undefined;
}

export const adjustmentSchema = z.object({
	change: z.int(),
	reason: z.string(),
}) satisfies z.ZodType<AdjustStockRequest>;

/** What a person types on the left, what the API takes on the right. Limits are up to the API. */
export const adjustmentFormSchema = z.object({
	change: z
		.string()
		.trim()
		.min(1, { error: refusalText("general.required"), abort: true })
		.refine((typed) => readChange(typed) !== undefined, {
			error: refusalText("general.invalid_format"),
			abort: true,
		})
		.transform((typed) => readChange(typed) ?? 0)
		.refine((change) => Math.abs(change) <= MAX_NUMBER, refusalText("general.out_of_range")),
	reason: z.string().trim().min(1, refusalText("stock.reason_required")),
}) satisfies z.ZodType<AdjustStockRequest>;
