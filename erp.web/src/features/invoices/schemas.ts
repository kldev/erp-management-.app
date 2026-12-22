import { z } from "zod";
import {
	type AddEvidenceRequest,
	type ChangeInvoiceRequest,
	type CreateInvoiceRequest,
	type CreateOrderInvoiceRequest,
	Currency,
	EvidenceKind,
	InvoiceStatus,
	type PreviewInvoiceRequest,
	VatCategory,
} from "#/api/generated/models";
import { pageSchema } from "#/api/page";
import { daySchema } from "#/components/daySchema";
import { requiredText } from "#/components/typed";

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const invoiceIdSchema = z.guid();

/** What a person can do with an invoice that already exists. */
export const invoiceMoveSchema = z.object({
	id: invoiceIdSchema,
	move: z.enum(["send", "pay", "cancel"]),
	version: z.int(),
});

export type InvoiceMove = z.infer<typeof invoiceMoveSchema>["move"];

export const invoiceDeleteSchema = invoiceMoveSchema.omit({ move: true });

/** What a person types on the left, what the API takes on the right. */
export const dueDateFormSchema = z.object({ dueDate: daySchema });

export const dueDateChangeSchema = invoiceDeleteSchema.extend({ dueDate: z.string() });

/** What a person types on the left, what the API takes on the right. */
export const evidenceFormSchema = z.object({
	kind: z.enum(EvidenceKind),
	documentNumber: requiredText,
	documentDate: daySchema,
});

export type EvidenceValues = z.input<typeof evidenceFormSchema>;

export const evidenceSchema = invoiceDeleteSchema.extend({
	kind: z.enum(EvidenceKind),
	documentNumber: z.string(),
	documentDate: z.string(),
}) satisfies z.ZodType<AddEvidenceRequest>;

export const evidenceRemovalSchema = invoiceDeleteSchema.extend({ evidenceId: z.guid() });

const contentSchema = z.object({
	customerId: z.guid(),
	currency: z.enum(Currency),
	dueDate: z.string(),
	lines: z.array(
		z.object({
			name: z.string(),
			vatCategory: z.enum(VatCategory),
			quantity: z.int(),
			unitPrice: z.object({ amount: z.string(), currency: z.enum(Currency) }),
		}),
	),
});

export const createInvoiceSchema = contentSchema satisfies z.ZodType<CreateInvoiceRequest>;

export const invoicePreviewSchema = contentSchema.pick({
	currency: true,
	lines: true,
}) satisfies z.ZodType<PreviewInvoiceRequest>;

export const changeInvoiceSchema = contentSchema.extend({
	id: invoiceIdSchema,
	version: z.int(),
}) satisfies z.ZodType<ChangeInvoiceRequest>;

/** A new invoice may start with the customer from whose page it was opened. */
export const newInvoiceSearchSchema = z.object({
	customerId: z.guid().optional().catch(undefined),
});

export const createOrderInvoiceSchema = z.object({
	orderId: z.guid(),
	dueDate: z.string(),
}) satisfies z.ZodType<CreateOrderInvoiceRequest>;

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const invoiceFiltersSchema = z.object({
	// The router reads the end of a number, ?search=00012, as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	status: z
		.enum({ ...InvoiceStatus, overdue: "overdue", no_evidence: "no_evidence" })
		.optional()
		.catch(undefined),
	customerId: z.guid().optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type InvoiceFilters = z.infer<typeof invoiceFiltersSchema>;
