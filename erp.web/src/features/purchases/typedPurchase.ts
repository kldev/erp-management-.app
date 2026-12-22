import { z } from "zod";
import {
	type CreatePurchaseRequest,
	Currency,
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
};

/** What a person has entered so far. */
export type TypedPurchase = { supplier: SupplierResponse | null; lines: TypedLine[] };

export const MAX_LINES = 100;
export const TOO_MANY_LINES = `A purchase has at most ${MAX_LINES} products.`;

/** Checked here too, because only complete lines can be counted by the API. */
const lineSchema = z.object({
	productId: z.string(),
	quantity: typedQuantity,
	unitCost: typedPrice(Currency.PLN),
}) satisfies z.ZodType<PurchaseLineRequest>;

const purchaseSchema = z.object({
	supplierId: requiredText,
	currency: z.enum(Currency),
	lines: z
		.array(lineSchema)
		.min(1, refusalText("purchase_order.no_lines"))
		.max(MAX_LINES, TOO_MANY_LINES),
}) satisfies z.ZodType<CreatePurchaseRequest>;

/** The cost from the catalog is only a hint: the supplier may ask for another price. */
export function newLine(product: ProductResponse): TypedLine {
	return { product, quantity: "1", unitCost: product.cost.amount };
}

/** A draft to change. */
export function toTyped(purchase: PurchaseResponse, supplier: SupplierResponse): TypedPurchase {
	return {
		supplier,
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

export function checkPurchase({ supplier, lines }: TypedPurchase): Checked {
	const checked = purchaseSchema.safeParse({
		supplierId: supplier?.id ?? "",
		currency: Currency.PLN,
		lines: lines.map(toRequest),
	});
	return checked.success ? { purchase: checked.data } : { errors: errorsByField(checked.error) };
}

/** Lines that the API can count. The others wait until they are corrected. */
export function completeLines(lines: TypedLine[]): PurchaseLineRequest[] {
	return lines.length > MAX_LINES
		? []
		: lines.flatMap((line) => lineSchema.safeParse(toRequest(line)).data ?? []);
}

/** From top to bottom, so the first wrong one gets the focus. */
export function fieldsOf({ lines }: TypedPurchase): string[] {
	return [
		"supplierId",
		...lines.flatMap((_, i) => [`lines[${i}].quantity`, `lines[${i}].unitCost`]),
		"lines",
	];
}

/** Whether leaving the page would lose something. */
export function isTyped(values: TypedPurchase, initial: TypedPurchase) {
	const text = ({ supplier, lines }: TypedPurchase) =>
		JSON.stringify([supplier?.id, lines.map(toRequest)]);
	return text(values) !== text(initial);
}

const toRequest = ({ product, quantity, unitCost }: TypedLine) => ({
	productId: product.id,
	quantity,
	unitCost,
});
