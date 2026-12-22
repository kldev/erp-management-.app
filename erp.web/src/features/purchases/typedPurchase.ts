import { z } from "zod";
import {
	type CreatePurchaseRequest,
	Currency,
	type MoneyBody,
	type ProductResponse,
	type PurchaseLineRequest,
	type PurchaseResponse,
	type SupplierResponse,
} from "#/api/generated/models";
import { errorsByField, requiredText, typedPrice, typedQuantity } from "#/components/typed";
import { refusalText } from "#/texts/refusals";

/** One product of the purchase, with the numbers as they were typed. */
export type TypedLine = {
	product: Pick<ProductResponse, "id" | "sku" | "name" | "active">;
	quantity: string;
	unitCost: string;
	/** The cost from the catalog, when the product was added here. */
	hint?: MoneyBody;
};

/** What a person has entered so far. */
export type TypedPurchase = {
	supplier: SupplierResponse | null;
	/** Of all prices. */
	currency: Currency;
	lines: TypedLine[];
};

export const MAX_LINES = 100;
export const TOO_MANY_LINES = `A purchase has at most ${MAX_LINES} products.`;

/** Checked here too, because only complete lines can be counted by the API. */
const lineSchema = (currency: Currency) =>
	z.object({
		productId: z.string(),
		quantity: typedQuantity,
		unitCost: typedPrice(currency),
	}) satisfies z.ZodType<PurchaseLineRequest>;

const purchaseSchema = (currency: Currency) =>
	z.object({
		supplierId: requiredText,
		currency: z.enum(Currency),
		lines: z
			.array(lineSchema(currency))
			.min(1, refusalText("purchase_order.no_lines"))
			.max(MAX_LINES, TOO_MANY_LINES),
	}) satisfies z.ZodType<CreatePurchaseRequest>;

/** The cost from the catalog is only a hint: the supplier may ask for another price. */
export function newLine(product: ProductResponse, currency: Currency): TypedLine {
	const hint = product.cost;
	return { product, quantity: "1", unitCost: hintIn(currency, hint), hint };
}

/** In another currency the same number would be a wrong price. */
const hintIn = (currency: Currency, hint?: MoneyBody) =>
	hint?.currency === currency ? hint.amount : "";

/** Typed prices stay as they are. Only a hint that nobody changed goes away, and comes back. */
export function inCurrency(currency: Currency, { lines, ...before }: TypedPurchase) {
	return {
		currency,
		lines: lines.map((line) =>
			line.unitCost === hintIn(before.currency, line.hint)
				? { ...line, unitCost: hintIn(currency, line.hint) }
				: line,
		),
	};
}

/** A draft to change. */
export function toTyped(purchase: PurchaseResponse, supplier: SupplierResponse): TypedPurchase {
	return {
		supplier,
		currency: purchase.netTotal.currency,
		lines: purchase.lines.map((line) => ({
			product: {
				id: line.productId,
				sku: line.sku,
				name: line.productName,
				active: line.productActive,
			},
			quantity: String(line.quantity),
			unitCost: line.unitCost.amount,
		})),
	};
}

export type Checked =
	| { purchase: CreatePurchaseRequest; errors?: undefined }
	/** Texts by the names of the fields, which are the same as in the API. */
	| { purchase?: undefined; errors: Record<string, string> };

export function checkPurchase({ supplier, currency, lines }: TypedPurchase): Checked {
	const checked = purchaseSchema(currency).safeParse({
		supplierId: supplier?.id ?? "",
		currency,
		lines: lines.map(toRequest),
	});
	return checked.success ? { purchase: checked.data } : { errors: errorsByField(checked.error) };
}

/** Lines that the API can count. The others wait until they are corrected. */
export function completeLines(lines: TypedLine[], currency: Currency): PurchaseLineRequest[] {
	const schema = lineSchema(currency);
	return lines.length > MAX_LINES
		? []
		: lines.flatMap((line) => schema.safeParse(toRequest(line)).data ?? []);
}

/** From top to bottom, so the first wrong one gets the focus. */
export function fieldsOf({ lines }: TypedPurchase): string[] {
	return [
		"supplierId",
		"currency",
		...lines.flatMap((_, i) => [`lines[${i}].quantity`, `lines[${i}].unitCost`]),
		"lines",
	];
}

/** Whether leaving the page would lose something. */
export function isTyped(values: TypedPurchase, initial: TypedPurchase) {
	const text = ({ supplier, currency, lines }: TypedPurchase) =>
		JSON.stringify([supplier?.id, currency, lines.map(toRequest)]);
	return text(values) !== text(initial);
}

const toRequest = ({ product, quantity, unitCost }: TypedLine) => ({
	productId: product.id,
	quantity,
	unitCost,
});
