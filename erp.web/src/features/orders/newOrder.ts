import { z } from "zod";
import {
	CountryCode,
	type CreateOrderRequest,
	type CustomerResponse,
	type OrderLineRequest,
	type ProductResponse,
} from "#/api/generated/models";
import { toAmount } from "#/components/MoneyField";
import { refusalText } from "#/texts/refusals";

export type DeliveryChoice = "customer" | "other" | "pickup";

/** One product of the order, with the numbers as they were typed. */
export type TypedLine = { product: ProductResponse; quantity: string; discount: string };

export type TypedAddress = { street: string; postalCode: string; city: string };

/** What a person has entered so far. */
export type NewOrder = {
	customer: CustomerResponse | null;
	delivery: DeliveryChoice;
	/** Stays also when another delivery is chosen, so nothing typed is lost. */
	address: TypedAddress;
	lines: TypedLine[];
};

export const MAX_LINES = 100;
export const TOO_MANY_LINES = `An order has at most ${MAX_LINES} products.`;
const MAX_QUANTITY = 1_000_000;

const required = z.string().trim().min(1, refusalText("general.required"));

/** The numbers are checked here too, because only complete lines can be counted by the API. */
const lineSchema = z.object({
	productId: z.string(),
	quantity: required
		.regex(/^-?\d+$/, { error: refusalText("general.invalid_format"), abort: true })
		.transform(Number)
		.pipe(
			z
				.number()
				.min(1, refusalText("general.out_of_range"))
				.max(MAX_QUANTITY, refusalText("general.out_of_range")),
		),
	discount: z
		.string()
		.transform(toAmount)
		.pipe(
			z
				.string()
				.regex(/^(100(\.0{1,2})?|\d{1,2}(\.\d{1,2})?)?$/, refusalText("order.invalid_discount")),
		),
}) satisfies z.ZodType<OrderLineRequest>;

const orderSchema = z
	.object({
		customerId: required,
		delivery: z.enum(["customer", "other", "pickup"], "Choose where the goods go."),
		deliveryAddress: z
			.object({
				street: required,
				postalCode: required,
				city: required,
				country: z.enum(CountryCode),
			})
			.nullable(),
		lines: z.array(lineSchema).min(1, refusalText("order.no_lines")).max(MAX_LINES, TOO_MANY_LINES),
	})
	.transform(({ delivery, ...order }) => ({
		...order,
		pickup: delivery === "pickup",
	})) satisfies z.ZodType<CreateOrderRequest>;

/** Goods go only to Poland, so the address of some customers cannot be used. */
export function isAbroad(customer: CustomerResponse | null) {
	return customer !== null && customer.address.country !== CountryCode.PL;
}

/** Nothing when the choice does not fit the customer. The person has to choose again. */
export function deliveryOf({ customer, delivery }: NewOrder): DeliveryChoice | undefined {
	return delivery === "customer" && isAbroad(customer) ? undefined : delivery;
}

export type Checked =
	| { order: CreateOrderRequest; errors?: undefined }
	/** Texts by the names of the fields, which are the same as in the API. */
	| { order?: undefined; errors: Record<string, string> };

export function checkNewOrder(values: NewOrder): Checked {
	const delivery = deliveryOf(values);
	const { customer, address, lines } = values;
	const deliveryAddress = {
		customer: customer?.address ?? null,
		other: { ...address, country: CountryCode.PL },
		pickup: null,
	};
	const checked = orderSchema.safeParse({
		customerId: customer?.id ?? "",
		delivery,
		deliveryAddress: delivery ? deliveryAddress[delivery] : null,
		lines: lines.map(toRequest),
	});
	if (checked.success) {
		return { order: checked.data };
	}
	const errors: Record<string, string> = {};
	for (const { path, message } of checked.error.issues) {
		errors[z.core.toDotPath(path)] ??= message;
	}
	return { errors };
}

/** Lines that the API can count. The others wait until they are corrected. */
export function completeLines(lines: TypedLine[]): OrderLineRequest[] {
	return lines.length > MAX_LINES
		? []
		: lines.flatMap((line) => lineSchema.safeParse(toRequest(line)).data ?? []);
}

/** From top to bottom, so the first wrong one gets the focus. */
export function fieldsOf(values: NewOrder): string[] {
	return [
		"customerId",
		"delivery",
		...(values.delivery === "other"
			? ["deliveryAddress.street", "deliveryAddress.postalCode", "deliveryAddress.city"]
			: []),
		...values.lines.flatMap((_, i) => [`lines[${i}].quantity`, `lines[${i}].discount`]),
		"lines",
	];
}

/** Whether leaving the page would lose something. A customer that came with the address is not typed. */
export function isTyped(values: NewOrder, given: CustomerResponse | null) {
	return (
		(values.customer !== null && values.customer.id !== given?.id) ||
		values.lines.length > 0 ||
		Object.values(values.address).some((text) => text.trim() !== "")
	);
}

/** Not crypto.randomUUID: a browser has it only over HTTPS, and in an office the address may be plain HTTP. */
export function newRequestKey() {
	const bytes = crypto.getRandomValues(new Uint8Array(16));
	bytes[6] = ((bytes[6] ?? 0) & 0x0f) | 0x40;
	bytes[8] = ((bytes[8] ?? 0) & 0x3f) | 0x80;
	const hex = Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
	return hex.replace(/^(.{8})(.{4})(.{4})(.{4})/, "$1-$2-$3-$4-");
}

const toRequest = ({ product, quantity, discount }: TypedLine) => ({
	productId: product.id,
	quantity,
	discount,
});
