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
import { errorsByField, requiredText, typedPrice, typedQuantity } from "#/components/typed";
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
	/** Of all prices. Another one leaves the typed numbers as they are. */
	currency: Currency;
	lines: TypedLine[];
};

export const MAX_LINES = 100;
export const TOO_MANY_LINES = `An invoice has at most ${MAX_LINES} lines.`;
const MAX_NAME = 200;

/** Checked here too, because only complete lines can be counted by the API. */
const lineSchema = (currency: Currency) =>
	z.object({
		name: requiredText.max(MAX_NAME, refusalText("general.too_long")),
		vatCategory: z.enum(VatCategory),
		quantity: typedQuantity,
		unitPrice: typedPrice(currency),
	}) satisfies z.ZodType<InvoiceLineRequest>;

const invoiceSchema = (currency: Currency) =>
	z.object({
		customerId: requiredText,
		currency: z.enum(Currency),
		dueDate: daySchema,
		lines: z
			.array(lineSchema(currency))
			.min(1, refusalText("invoice.no_lines"))
			.max(MAX_LINES, TOO_MANY_LINES),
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
	return {
		customer,
		dueDate: dayText(suggestedDueDate()),
		currency: Currency.PLN,
		lines: [newLine([])],
	};
}

/** A draft to change. */
export function toTyped(invoice: InvoiceResponse, customer: CustomerResponse): TypedInvoice {
	return {
		customer,
		dueDate: dayText(invoice.dueDate),
		currency: invoice.totals.gross.currency,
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

export function checkInvoice({ customer, dueDate, currency, lines }: TypedInvoice): Checked {
	const checked = invoiceSchema(currency).safeParse({
		customerId: customer?.id ?? "",
		currency,
		dueDate,
		lines,
	});
	return checked.success ? { invoice: checked.data } : { errors: errorsByField(checked.error) };
}

export type CompleteLine = InvoiceLineRequest & { key: number };

/** Lines that the API can count. The others wait until they are corrected. */
export function completeLines(lines: TypedLine[], currency: Currency): CompleteLine[] {
	const schema = lineSchema(currency);
	return lines.length > MAX_LINES
		? []
		: lines.flatMap((line) => {
				const { data } = schema.safeParse(line);
				return data ? { ...data, key: line.key } : [];
			});
}

/** From top to bottom, so the first wrong one gets the focus. */
export function fieldsOf({ lines }: TypedInvoice): string[] {
	return [
		"customerId",
		"dueDate",
		"currency",
		...lines.flatMap((_, i) =>
			["name", "vatCategory", "quantity", "unitPrice"].map((field) => `lines[${i}].${field}`),
		),
		"lines",
	];
}

/** Whether leaving the page would lose something. */
export function isTyped(values: TypedInvoice, initial: TypedInvoice) {
	const text = ({ customer, dueDate, currency, lines }: TypedInvoice) =>
		JSON.stringify([customer?.id, dueDate, currency, lines]);
	return text(values) !== text(initial);
}
