import { expect, test } from "vitest";
import type { CustomerResponse, InvoiceResponse } from "#/api/generated/models";
import {
	checkInvoice,
	completeLines,
	fieldsOf,
	isTyped,
	newInvoice,
	newLine,
	type TypedInvoice,
	type TypedLine,
	toTyped,
} from "#/features/invoices/typedInvoice";

const customer = { id: "c1" } as CustomerResponse;
const line = (change: Partial<TypedLine> = {}): TypedLine => ({
	key: 1,
	name: "Montaż",
	vatCategory: "reduced",
	quantity: "2",
	unitPrice: "450,5",
	...change,
});
const invoice = (change: Partial<TypedInvoice> = {}): TypedInvoice => ({
	customer,
	dueDate: "5.1.2027",
	currency: "PLN",
	lines: [line()],
	...change,
});

test("sends dates and numbers as the API takes them", () => {
	expect(checkInvoice(invoice()).invoice).toEqual({
		customerId: "c1",
		currency: "PLN",
		dueDate: "2027-01-05",
		lines: [
			{
				name: "Montaż",
				vatCategory: "reduced",
				quantity: 2,
				unitPrice: { amount: "450.5", currency: "PLN" },
			},
		],
	});
});

test("another currency leaves the typed price as it is", () => {
	expect(checkInvoice(invoice({ currency: "EUR" })).invoice).toMatchObject({
		currency: "EUR",
		lines: [{ unitPrice: { amount: "450.5", currency: "EUR" } }],
	});
	expect(completeLines([line()], "EUR")[0]?.unitPrice.currency).toBe("EUR");
});

test("finds all errors at once, under the names of the API", () => {
	const wrong = invoice({
		customer: null,
		dueDate: "31.02.2027",
		lines: [
			line({ name: " ", quantity: "", unitPrice: "" }),
			line({ name: "a".repeat(201), quantity: "1.5", unitPrice: "1.234" }),
			line({ quantity: "0", unitPrice: "-1" }),
			line({ quantity: "1000001", unitPrice: "10000000" }),
		],
	});
	const { errors = {} } = checkInvoice(wrong);

	const [required, format, range] = [
		"This field is required.",
		"This value has a wrong format.",
		"This value is out of the allowed range.",
	];
	expect(errors).toEqual({
		customerId: required,
		dueDate: "Enter a full date, e.g. 23 Oct 2026.",
		"lines[0].name": required,
		"lines[0].quantity": required,
		"lines[0].unitPrice": required,
		"lines[1].name": "This text is too long.",
		"lines[1].quantity": format,
		"lines[1].unitPrice": format,
		"lines[2].quantity": range,
		"lines[2].unitPrice": range,
		"lines[3].quantity": range,
		"lines[3].unitPrice": range,
	});
	// Each of them has a field that can show it.
	expect(fieldsOf(wrong)).toEqual(expect.arrayContaining(Object.keys(errors)));
});

test("takes the limits themselves", () => {
	const lines = [
		line({ quantity: "1", unitPrice: "0" }),
		line({ quantity: "1000000", unitPrice: "9999999.99", name: "a".repeat(200) }),
	];
	expect(checkInvoice(invoice({ lines })).errors).toBeUndefined();
});

test("an invoice has from 1 to 100 lines", () => {
	const many = Array.from({ length: 101 }, () => line());
	expect(checkInvoice(invoice({ lines: [] })).errors).toEqual({ lines: "Add at least one line." });
	expect(checkInvoice(invoice({ lines: many })).errors).toEqual({
		lines: "An invoice has at most 100 lines.",
	});
	expect(completeLines(many, "PLN")).toEqual([]);
	expect(completeLines(many.slice(1), "PLN")).toHaveLength(100);
});

test("complete lines keep their keys, also when another one is wrong", () => {
	const lines = [line({ key: 4, name: "" }), line({ key: 7 })];
	expect(completeLines(lines, "PLN").map(({ key }) => key)).toEqual([7]);
	expect(newLine(lines).key).toBe(8);
});

test("an empty form is not something typed", () => {
	const initial = newInvoice(customer);
	expect(initial.lines).toHaveLength(1);
	expect(isTyped({ ...initial }, initial)).toBe(false);
	expect(isTyped({ ...initial, customer: null }, initial)).toBe(true);
	expect(isTyped({ ...initial, dueDate: "" }, initial)).toBe(true);
	expect(isTyped({ ...initial, currency: "EUR" }, initial)).toBe(true);
	expect(isTyped({ ...initial, lines: [] }, initial)).toBe(true);
});

test.each(["PLN", "EUR"] as const)(
	"a draft in %s saved without a change is the same",
	(currency) => {
		const lines = [
			{
				name: "Montaż",
				vatCategory: "zero",
				quantity: 3,
				unitPrice: { amount: "10.00", currency },
			},
		];
		const totals = { gross: { amount: "30.00", currency } };
		const draft = { dueDate: "2027-01-05", lines, totals } as InvoiceResponse;
		expect(checkInvoice(toTyped(draft, customer)).invoice).toEqual({
			customerId: "c1",
			currency,
			dueDate: "2027-01-05",
			lines,
		});
	},
);
