import { z } from "zod";
import {
	type ChangeCustomerAddressRequest,
	type ChangeCustomerDetailsRequest,
	type ChangeCustomerEmailRequest,
	type ChangeCustomerPhoneRequest,
	type ConfirmVatNumberRequest,
	CountryCode,
	type CreateCustomerRequest,
	CustomerKind,
} from "#/api/generated/models";
import { pageSchema } from "#/api/page";
import { refusalText } from "#/texts/refusals";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const customerIdSchema = z.guid();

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

const required = z.string().trim().min(1, refusalText("general.required"));
const optional = z.string().trim();

/** What a person types on the left, what the API takes on the right. Limits and formats are up to the API. */
export const customerFormSchema = z
	.object({
		kind: z.enum(CustomerKind),
		name: required,
		taxNumber: z.object({ country: z.enum(CountryCode), number: optional }),
		address: z.object({
			street: required,
			postalCode: required,
			city: required,
			country: z.enum(CountryCode),
		}),
		email: optional,
		phone: optional,
	})
	.refine(({ kind, taxNumber }) => kind === "person" || taxNumber.number !== "", {
		path: ["taxNumber", "number"],
		error: refusalText("customer.tax_number_required"),
		// Also when another field is wrong, so all the errors come at once.
		when: () => true,
	})
	// The number typed before a change to a person stays only in the form.
	.transform(({ taxNumber, ...customer }) => ({
		...customer,
		taxNumber: customer.kind === "person" ? null : taxNumber,
	})) satisfies z.ZodType<CreateCustomerRequest>;

export type CustomerValues = z.input<typeof customerFormSchema>;

export const customerSchema = z.object({
	kind: z.enum(CustomerKind),
	name: z.string(),
	taxNumber: z.object({ country: z.enum(CountryCode), number: z.string() }).nullable(),
	address: z.object({
		street: z.string(),
		postalCode: z.string(),
		city: z.string(),
		country: z.enum(CountryCode),
	}),
	email: z.string(),
	phone: z.string(),
}) satisfies z.ZodType<CreateCustomerRequest>;

/** Each part changes with its own operation. */
const customerPartsSchema = customerSchema.extend({ version: z.int() });

export const customerDetailsChangeSchema = customerPartsSchema.pick({
	kind: true,
	name: true,
	taxNumber: true,
	version: true,
}) satisfies z.ZodType<ChangeCustomerDetailsRequest>;

export const customerAddressChangeSchema = customerPartsSchema.pick({
	address: true,
	version: true,
}) satisfies z.ZodType<ChangeCustomerAddressRequest>;

export const customerEmailChangeSchema = customerPartsSchema.pick({
	email: true,
	version: true,
}) satisfies z.ZodType<ChangeCustomerEmailRequest>;

export const customerPhoneChangeSchema = customerPartsSchema.pick({
	phone: true,
	version: true,
}) satisfies z.ZodType<ChangeCustomerPhoneRequest>;

export const confirmationFormSchema = z.object({ note: required });

export const vatNumberConfirmationSchema = z.object({
	note: z.string(),
	version: z.int(),
}) satisfies z.ZodType<ConfirmVatNumberRequest>;
