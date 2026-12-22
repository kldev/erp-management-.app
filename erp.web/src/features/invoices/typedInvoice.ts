import { z } from "zod";
import {
	type CreateInvoiceRequest,
	Currency,
	type CustomerResponse,
	type InvoiceLineRequest,
	type InvoiceResponse,
	VatCategory,
} from "#/api/generated/models";
import { daySchema } from "#/components/daySchema";
import { dayText } from "#/components/days";
import { toAmount } from "#/components/MoneyField";
import { errorsByField, requiredText, typedQuantity } from "#/components/typed";
import { suggestedDueDate } from "#/features/invoices/dueDate";
import { refusalText } from "#/texts/refusals";

/** One line with everything as it was typed. */
export type TypedLine = {
	/** Only for the page: two lines may be the same. */
	key: number;
	name: string;
	vatCategory: VatCategory;
	quantity: string;
	unitPrice: string;
};

/** What a person has entered so far. */
export type TypedInvoice = {
	customer: CustomerResponse | null;
	dueDate: string;
	lines: TypedLine[];
};

export const MAX_LINES = 100;
export const TOO_MANY_LINES = `An invoice has at most ${MAX_LINES} lines.`;
const MAX_NAME = 200;
const MAX_PRICE = 9_999_999.99;

/** Checked here too, because only complete lines can be counted by the API. */
const lineSchema = z.object({
	name: requiredText.max(MAX_NAME, refusalText("general.too_long")),
	vatCategory: z.enum(VatCategory),
	quantity: typedQuantity,
	unitPrice: requiredText
		.transform(toAmount)
		.pipe(
			z
				.string()
				.regex(/^-?\d+(\.\d{1,2})?$/, {
					error: refusalText("general.invalid_format"),
					abort: true,
				})
				.refine(
					(amount) => Number(amount) >= 0 && Number(amount) <= MAX_PRICE,
					refusalText("general.out_of_range"),
				),
		)
		.transform((amount) => ({ amount, currency: Currency.PLN })),
}) satisfies z.ZodType<InvoiceLineRequest>;

const invoiceSchema = z.object({
	customerId: requiredText,
	dueDate: daySchema,
	lines: z.array(lineSchema).min(1, refusalText("invoice.no_lines")).max(MAX_LINES, TOO_MANY_LINES),
}) satisfies z.ZodType<CreateInvoiceRequest>;

export function newLine(lines: TypedLine[]): TypedLine {
	return {
		key: Math.max(0, ...lines.map(({ key }) => key)) + 1,
		name: "",
		vatCategory: "standard",
		quantity: "1",
		unitPrice: "",
	};
}

/** Ready for the first line, because every invoice has one. */
export function newInvoice(customer: CustomerResponse | null): TypedInvoice {
	return { customer, dueDate: dayText(suggestedDueDate()), lines: [newLine([])] };
}

/** A draft to change. */
export function toTyped(invoice: InvoiceResponse, customer: CustomerResponse): TypedInvoice {
	return {
		customer,
		dueDate: dayText(invoice.dueDate),
		lines: invoice.lines.map(({ name, vatCategory, quantity, unitPrice }, index) => ({
			key: index + 1,
			name,
			vatCategory,
			quantity: String(quantity),
			unitPrice: unitPrice.amount,
		})),
	};
}

export type Checked =
	| { invoice: CreateInvoiceRequest; errors?: undefined }
	/** Texts by the names of the fields, which are the same as in the API. */
	| { invoice?: undefined; errors: Record<string, string> };

export function checkInvoice({ customer, dueDate, lines }: TypedInvoice): Checked {
	const checked = invoiceSchema.safeParse({ customerId: customer?.id ?? "", dueDate, lines });
	return checked.success ? { invoice: checked.data } : { errors: errorsByField(checked.error) };
}

export type CompleteLine = InvoiceLineRequest & { key: number };

/** Lines that the API can count. The others wait until they are corrected. */
export function completeLines(lines: TypedLine[]): CompleteLine[] {
	return lines.length > MAX_LINES
		? []
		: lines.flatMap((line) => {
				const { data } = lineSchema.safeParse(line);
				return data ? { ...data, key: line.key } : [];
			});
}

/** From top to bottom, so the first wrong one gets the focus. */
export function fieldsOf({ lines }: TypedInvoice): string[] {
	return [
		"customerId",
		"dueDate",
		...lines.flatMap((_, i) =>
			["name", "vatCategory", "quantity", "unitPrice"].map((field) => `lines[${i}].${field}`),
		),
		"lines",
	];
}

/** Whether leaving the page would lose something. */
export function isTyped(values: TypedInvoice, initial: TypedInvoice) {
	const text = ({ customer, dueDate, lines }: TypedInvoice) =>
		JSON.stringify([customer?.id, dueDate, lines]);
	return text(values) !== text(initial);
}
