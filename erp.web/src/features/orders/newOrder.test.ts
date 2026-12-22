import { expect, test } from "vitest";
import type { CustomerResponse, ProductResponse } from "#/api/generated/models";
import {
	checkNewOrder,
	completeLines,
	deliveryOf,
	fieldsOf,
	isTyped,
	type NewOrder,
	newRequestKey,
} from "#/features/orders/newOrder";

const address = { street: "Długa 14", postalCode: "31-147", city: "Kraków", country: "PL" };
const customer = { id: "c1", address } as CustomerResponse;
const abroad = { id: "c2", address: { ...address, country: "DE" } } as CustomerResponse;
const line = (id: string, quantity = "1", discount = "") => ({
	product: { id } as ProductResponse,
	quantity,
	discount,
});

const order = (change: Partial<NewOrder> = {}): NewOrder => ({
	customer,
	delivery: "customer",
	address: { street: "", postalCode: "", city: "" },
	lines: [line("p1", " 30 ", "12,5")],
	...change,
});

test("sends numbers as the API takes them, to the address of the customer", () => {
	expect(checkNewOrder(order()).order).toEqual({
		customerId: "c1",
		pickup: false,
		deliveryAddress: address,
		lines: [{ productId: "p1", quantity: 30, discount: "12.5" }],
	});
});

test("another address is always in Poland, and a pickup has none", () => {
	const typed = { street: " Krótka 2 ", postalCode: "00-001", city: "Warszawa" };
	expect(
		checkNewOrder(order({ delivery: "other", address: typed })).order?.deliveryAddress,
	).toEqual({ ...typed, street: "Krótka 2", country: "PL" });
	expect(
		checkNewOrder(order({ customer: abroad, delivery: "pickup", address: typed })).order,
	).toMatchObject({ pickup: true, deliveryAddress: null });
});

test("the address of a customer from abroad cannot be used", () => {
	expect(deliveryOf(order({ customer: abroad }))).toBeUndefined();
	expect(checkNewOrder(order({ customer: abroad })).errors).toEqual({
		delivery: "Choose where the goods go.",
	});
});

test("finds all errors at once, under the names of the API", () => {
	const wrong = order({
		customer: null,
		delivery: "other",
		lines: [line("p1", ""), line("p2", "1.5", "101"), line("p3", "0", "1.234")],
	});
	const { errors = {} } = checkNewOrder(wrong);

	expect(errors).toEqual({
		customerId: "This field is required.",
		"deliveryAddress.street": "This field is required.",
		"deliveryAddress.postalCode": "This field is required.",
		"deliveryAddress.city": "This field is required.",
		"lines[0].quantity": "This field is required.",
		"lines[1].quantity": "This value has a wrong format.",
		"lines[1].discount": "A discount is from 0 to 100 percent, with at most two decimal places.",
		"lines[2].quantity": "This value is out of the allowed range.",
		"lines[2].discount": "A discount is from 0 to 100 percent, with at most two decimal places.",
	});
	// Each of them has a field that can show it.
	expect(fieldsOf(wrong)).toEqual(expect.arrayContaining(Object.keys(errors)));
});

test("an order has from 1 to 100 products", () => {
	const many = Array.from({ length: 101 }, (_, i) => line(`p${i}`));
	expect(checkNewOrder(order({ lines: [] })).errors).toEqual({
		lines: "Add at least one product.",
	});
	expect(checkNewOrder(order({ lines: many })).errors).toEqual({
		lines: "An order has at most 100 products.",
	});
	expect(completeLines(many)).toEqual([]);
	expect(completeLines(many.slice(1))).toHaveLength(100);
});

test("only complete lines are counted", () => {
	expect(
		completeLines([
			line("p1", ""),
			line("p2", "1000000", "100"),
			line("p3", "1000001"),
			line("p4", "2", "x"),
			line("p5", "2", "0,01"),
		]),
	).toEqual([
		{ productId: "p2", quantity: 1_000_000, discount: "100" },
		{ productId: "p5", quantity: 2, discount: "0.01" },
	]);
});

test("a customer that came with the address is not something typed", () => {
	expect(isTyped(order({ lines: [] }), customer)).toBe(false);
	expect(isTyped(order({ lines: [] }), null)).toBe(true);
	expect(isTyped(order(), customer)).toBe(true);
	const address = { street: "", postalCode: "", city: "K" };
	expect(isTyped(order({ lines: [], address }), customer)).toBe(true);
});

test("each form gets its own key, a UUID", () => {
	const keys = Array.from({ length: 50 }, newRequestKey);
	expect(new Set(keys).size).toBe(50);
	for (const key of keys) {
		expect(key).toMatch(/^[\da-f]{8}-[\da-f]{4}-4[\da-f]{3}-[89ab][\da-f]{3}-[\da-f]{12}$/);
	}
});
