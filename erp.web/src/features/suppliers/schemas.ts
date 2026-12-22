import { z } from "zod";
import {
	type ChangeSupplierAddressRequest,
	type ChangeSupplierDetailsRequest,
	type ChangeSupplierEmailRequest,
	type ChangeSupplierPhoneRequest,
	CountryCode,
	type CreateSupplierRequest,
} from "#/api/generated/models";
import { pageSchema } from "#/api/page";
import { refusalText } from "#/texts/refusals";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const supplierIdSchema = z.guid();

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const supplierFiltersSchema = z.object({
	// The router reads a tax number, ?search=1234563218, as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	status: z.enum(["active", "inactive"]).optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type SupplierFilters = z.infer<typeof supplierFiltersSchema>;

const required = z.string().trim().min(1, refusalText("general.required"));
const optional = z.string().trim();

/** What a person types on the left, what the API takes on the right. Limits and formats are up to the API. */
export const supplierFormSchema = z.object({
	name: required,
	taxNumber: z.object({ country: z.enum(CountryCode), number: required }),
	address: z.object({
		street: required,
		postalCode: required,
		city: required,
		country: z.enum(CountryCode),
	}),
	email: optional,
	phone: optional,
}) satisfies z.ZodType<CreateSupplierRequest>;

export type SupplierValues = z.input<typeof supplierFormSchema>;

export const supplierSchema = z.object({
	name: z.string(),
	taxNumber: z.object({ country: z.enum(CountryCode), number: z.string() }),
	address: z.object({
		street: z.string(),
		postalCode: z.string(),
		city: z.string(),
		country: z.enum(CountryCode),
	}),
	email: z.string(),
	phone: z.string(),
}) satisfies z.ZodType<CreateSupplierRequest>;

/** Each part changes with its own operation. */
const supplierPartsSchema = supplierSchema.extend({ version: z.int() });

export const supplierDetailsChangeSchema = supplierPartsSchema.pick({
	name: true,
	taxNumber: true,
	version: true,
}) satisfies z.ZodType<ChangeSupplierDetailsRequest>;

export const supplierAddressChangeSchema = supplierPartsSchema.pick({
	address: true,
	version: true,
}) satisfies z.ZodType<ChangeSupplierAddressRequest>;

export const supplierEmailChangeSchema = supplierPartsSchema.pick({
	email: true,
	version: true,
}) satisfies z.ZodType<ChangeSupplierEmailRequest>;

export const supplierPhoneChangeSchema = supplierPartsSchema.pick({
	phone: true,
	version: true,
}) satisfies z.ZodType<ChangeSupplierPhoneRequest>;
