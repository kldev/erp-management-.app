import { z } from "zod";
import {
	type ChangeProductRequest,
	type CreateCategoryRequest,
	type CreateProductRequest,
	Currency,
	type RenameCategoryRequest,
	VatCategory,
} from "#/api/generated/models";
import { pageSchema } from "#/api/page";
import { toAmount } from "#/components/MoneyField";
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
	stock: z.enum(["low"]).optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type ProductFilters = z.infer<typeof productFiltersSchema>;

const required = z.string().trim().min(1, refusalText("general.required"));

/** Only presence. Everything else, e.g. the length, is up to the API. */
export const categorySchema = z.object({
	name: required,
}) satisfies z.ZodType<CreateCategoryRequest>;

export const categoryChangeSchema = categorySchema.extend({
	version: z.int(),
}) satisfies z.ZodType<RenameCategoryRequest>;

/** The same for a category and a product. */
export const activeChangeSchema = z.object({ active: z.boolean(), version: z.int() });

export type ActiveChange = z.infer<typeof activeChangeSchema>;

const typedAmount = required.transform((typed) => ({
	amount: toAmount(typed),
	currency: Currency.PLN,
}));

/** What a person types on the left, what the API takes on the right. Limits and formats are up to the API. */
export const productFormSchema = z.object({
	sku: required,
	name: required,
	description: z.string().trim(),
	categoryId: required,
	price: typedAmount,
	cost: typedAmount,
	vatCategory: z.enum(VatCategory),
	// Anything else would become another number or none at all.
	lowStockThreshold: required
		.regex(/^-?\d+$/, refusalText("general.invalid_format"))
		.transform(Number),
}) satisfies z.ZodType<CreateProductRequest>;

export type ProductValues = z.input<typeof productFormSchema>;

const moneySchema = z.object({ amount: z.string(), currency: z.enum(Currency) });

export const productSchema = z.object({
	sku: z.string(),
	name: z.string(),
	description: z.string(),
	categoryId: z.string(),
	price: moneySchema,
	cost: moneySchema,
	vatCategory: z.enum(VatCategory),
	lowStockThreshold: z.number(),
}) satisfies z.ZodType<CreateProductRequest>;

export const productChangeSchema = productSchema.extend({
	version: z.int(),
}) satisfies z.ZodType<ChangeProductRequest>;
