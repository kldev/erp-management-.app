import { expect, test } from "vitest";
import type { ProductResponse, PurchaseResponse, SupplierResponse } from "#/api/generated/models";
import {
	checkPurchase,
	completeLines,
	fieldsOf,
	inCurrency,
	isTyped,
	newLine,
	type TypedLine,
	type TypedPurchase,
	toTyped,
} from "#/features/purchases/typedPurchase";

const supplier = { id: "s1" } as SupplierResponse;
const lamp = { id: "p1", cost: { amount: "80.00", currency: "PLN" } } as ProductResponse;
const line = (change: Partial<TypedLine> = {}): TypedLine => ({
	product: lamp,
	quantity: "100",
	unitCost: "79,5",
	...change,
});
const purchase = (change: Partial<TypedPurchase> = {}): TypedPurchase => ({
	supplier,
	currency: "PLN",
	lines: [line()],
	...change,
});

test("sends numbers as the API takes them", () => {
	expect(checkPurchase(purchase()).purchase).toEqual({
		supplierId: "s1",
		currency: "PLN",
		lines: [{ productId: "p1", quantity: 100, unitCost: { amount: "79.5", currency: "PLN" } }],
	});
});

test("the cost from the catalog is a hint", () => {
	expect(newLine(lamp, "PLN")).toMatchObject({ quantity: "1", unitCost: "80.00" });
	expect(newLine(lamp, "EUR")).toMatchObject({ quantity: "1", unitCost: "" });
});

test("another currency takes away only the hint that nobody changed", () => {
	const lines = [newLine(lamp, "PLN"), { ...newLine(lamp, "PLN"), unitCost: "75" }, line()];
	const costs = ({ lines }: Pick<TypedPurchase, "lines">) => lines.map((each) => each.unitCost);
	const inEuro = { supplier, ...inCurrency("EUR", purchase({ lines })) };

	expect(costs(inEuro)).toEqual(["", "75", "79,5"]);
	expect(costs(inCurrency("PLN", inEuro))).toEqual(["80.00", "75", "79,5"]);
	const [first, ...others] = inEuro.lines;
	const typed = { ...inEuro, lines: [{ ...(first ?? line()), unitCost: "18.5" }, ...others] };
	expect(costs(inCurrency("PLN", typed))).toEqual(["18.5", "75", "79,5"]);
	expect(checkPurchase(typed).purchase).toMatchObject({
		currency: "EUR",
		lines: [{ unitCost: { amount: "18.5", currency: "EUR" } }, {}, {}],
	});
});

test("finds all errors at once, under the names of the API", () => {
	const wrong = purchase({
		supplier: null,
		lines: [
			line({ quantity: "", unitCost: "" }),
			line({ quantity: "1.5", unitCost: "1.234" }),
			line({ quantity: "0", unitCost: "-1" }),
			line({ quantity: "1000001", unitCost: "10000000" }),
		],
	});
	const { errors = {} } = checkPurchase(wrong);

	const [required, format, range] = [
		"This field is required.",
		"This value has a wrong format.",
		"This value is out of the allowed range.",
	];
	expect(errors).toEqual({
		supplierId: required,
		"lines[0].quantity": required,
		"lines[0].unitCost": required,
		"lines[1].quantity": format,
		"lines[1].unitCost": format,
		"lines[2].quantity": range,
		"lines[2].unitCost": range,
		"lines[3].quantity": range,
		"lines[3].unitCost": range,
	});
	// Each of them has a field that can show it.
	expect(fieldsOf(wrong)).toEqual(expect.arrayContaining(Object.keys(errors)));
});

test("takes the limits themselves", () => {
	const lines = [
		line({ quantity: "1", unitCost: "0" }),
		line({ quantity: "1000000", unitCost: "9999999.99" }),
	];
	expect(checkPurchase(purchase({ lines })).errors).toBeUndefined();
});

test("a purchase has from 1 to 100 products", () => {
	const many = Array.from({ length: 101 }, () => line());
	expect(checkPurchase(purchase({ lines: [] })).errors).toEqual({
		lines: "Add at least one product.",
	});
	expect(checkPurchase(purchase({ lines: many })).errors).toEqual({
		lines: "A purchase has at most 100 products.",
	});
	expect(completeLines(many, "PLN")).toEqual([]);
	expect(completeLines(many.slice(1), "PLN")).toHaveLength(100);
});

test("knows when something would be lost", () => {
	const initial = purchase();
	expect(isTyped(purchase(), initial)).toBe(false);
	expect(isTyped(purchase({ currency: "EUR" }), initial)).toBe(true);
	expect(isTyped(purchase({ supplier: null }), initial)).toBe(true);
	expect(isTyped(purchase({ lines: [line({ unitCost: "80" })] }), initial)).toBe(true);
	expect(isTyped(purchase({ lines: [] }), initial)).toBe(true);
});

test.each(["PLN", "EUR"] as const)(
	"a draft in %s saved without a change is the same",
	(currency) => {
		const unitCost = { amount: "10.00", currency };
		const lines = [{ productId: "p1", sku: "L-1", productName: "Lampa", quantity: 3, unitCost }];
		const draft = { lines, netTotal: { amount: "30.00", currency } } as PurchaseResponse;
		expect(checkPurchase(toTyped(draft, supplier)).purchase).toEqual({
			supplierId: "s1",
			currency,
			lines: [{ productId: "p1", quantity: 3, unitCost }],
		});
	},
);
