import { z } from "zod";
import {
	CountryCode,
	type CreateOrderRequest,
	Currency,
	type CustomerResponse,
	type OrderLineRequest,
	type ProductResponse,
} from "#/api/generated/models";
import { toAmount } from "#/components/MoneyField";
import { errorsByField, requiredText, typedQuantity } from "#/components/typed";
import { EU_COUNTRIES } from "#/texts/countries";
import { refusalText } from "#/texts/refusals";

export type DeliveryChoice = "customer" | "other" | "pickup";

/** One product of the order, with the numbers as they were typed. */
export type TypedLine = { product: ProductResponse; quantity: string; discount: string };

export type TypedAddress = {
	street: string;
	postalCode: string;
	city: string;
	/** Counts only for a company, because a person gets the goods in Poland. */
	country: CountryCode;
};

/** What a person has entered so far. */
export type NewOrder = {
	customer: CustomerResponse | null;
	/** Of all amounts of the order. */
	currency: Currency;
	delivery: DeliveryChoice;
	/** Stays also when another delivery is chosen, so nothing typed is lost. */
	address: TypedAddress;
	lines: TypedLine[];
};

export const MAX_LINES = 100;
export const TOO_MANY_LINES = `An order has at most ${MAX_LINES} products.`;

/** The numbers are checked here too, because only complete lines can be counted by the API. */
const lineSchema = z.object({
	productId: z.string(),
	quantity: typedQuantity,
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
		customerId: requiredText,
		currency: z.enum(Currency),
		delivery: z.enum(["customer", "other", "pickup"], "Choose where the goods go."),
		deliveryAddress: z
			.object({
				street: requiredText,
				postalCode: requiredText,
				city: requiredText,
				country: z.enum(CountryCode),
			})
			.nullable(),
		lines: z.array(lineSchema).min(1, refusalText("order.no_lines")).max(MAX_LINES, TOO_MANY_LINES),
	})
	.transform(({ delivery, ...order }) => ({
		...order,
		pickup: delivery === "pickup",
	})) satisfies z.ZodType<CreateOrderRequest>;

/** Where the goods of this customer may go. Before the choice only what everybody may have. */
export function deliveryCountries(customer: CustomerResponse | null): readonly CountryCode[] {
	return customer?.kind === "company" ? EU_COUNTRIES : [CountryCode.PL];
}

/** The address of some customers cannot be used. */
export function isTooFar(customer: CustomerResponse | null) {
	return customer !== null && !deliveryCountries(customer).includes(customer.address.country);
}

/** Nothing when the choice does not fit the customer. The person has to choose again. */
export function deliveryOf({ customer, delivery }: NewOrder): DeliveryChoice | undefined {
	return delivery === "customer" && isTooFar(customer) ? undefined : delivery;
}

export type Checked =
	| { order: CreateOrderRequest; errors?: undefined }
	/** Texts by the names of the fields, which are the same as in the API. */
	| { order?: undefined; errors: Record<string, string> };

export function checkNewOrder(values: NewOrder): Checked {
	const delivery = deliveryOf(values);
	const { customer, currency, address, lines } = values;
	const deliveryAddress = {
		customer: customer?.address ?? null,
		other: {
			...address,
			// The country may have been chosen for another customer.
			country: deliveryCountries(customer).length > 1 ? address.country : CountryCode.PL,
		},
		pickup: null,
	};
	const checked = orderSchema.safeParse({
		customerId: customer?.id ?? "",
		currency,
		delivery,
		deliveryAddress: delivery ? deliveryAddress[delivery] : null,
		lines: lines.map(toRequest),
	});
	return checked.success ? { order: checked.data } : { errors: errorsByField(checked.error) };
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
		...(values.delivery === "other" && deliveryCountries(values.customer).length > 1
			? ["deliveryAddress.country"]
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
		[values.address.street, values.address.postalCode, values.address.city].some(
			(text) => text.trim() !== "",
		)
	);
}

const toRequest = ({ product, quantity, discount }: TypedLine) => ({
	productId: product.id,
	quantity,
	discount,
});
