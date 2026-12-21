import { expect, test } from "vitest";
import { productFiltersSchema, productFormSchema } from "#/features/catalog/schemas";

const CATEGORY = "0198a1b2-0000-7000-8000-000000000001";

test("reads the filters from the address", () => {
	const filters = { search: "LMP", category: CATEGORY, status: "inactive", stock: "low", page: 3 };

	expect(productFiltersSchema.parse(filters)).toEqual(filters);
	// A SKU may look like a number.
	expect(productFiltersSchema.parse({ search: 123 })).toEqual({ search: "123" });
});

test.each([
	{ category: "lamps" },
	{ category: "../accounts" },
	{ status: "deleted" },
	{ stock: "high" },
	{ page: 0 },
	{ search: "a".repeat(201) },
])("leaves out a wrong value and keeps the others: %o", (wrong) => {
	const filters = { search: "LMP", category: CATEGORY, status: "active", stock: "low", page: 2 };
	const [name] = Object.keys(wrong);

	expect(productFiltersSchema.parse({ ...filters, ...wrong })).toEqual({
		...filters,
		[String(name)]: undefined,
	});
});

const typed = {
	sku: " LMP-001 ",
	name: "Lampa",
	description: "",
	categoryId: CATEGORY,
	price: "129,99",
	cost: " 80 ",
	vatCategory: "standard",
	lowStockThreshold: "20",
};

test("turns the typed text into what the API takes", () => {
	expect(productFormSchema.parse(typed)).toEqual({
		...typed,
		sku: "LMP-001",
		price: { amount: "129.99", currency: "PLN" },
		cost: { amount: "80", currency: "PLN" },
		lowStockThreshold: 20,
	});
});

test.each([
	// Not a different number without a word. The API refuses these.
	["price", "13,840.70", { amount: "13.840.70", currency: "PLN" }],
	["price", "1 249", { amount: "1 249", currency: "PLN" }],
	["lowStockThreshold", "-1", -1],
])("%s typed as %s is left to the API", (field, text, sent) => {
	expect(productFormSchema.parse({ ...typed, [field]: text })).toHaveProperty(field, sent);
});

test.each(["", " ", "2.5", "2,5", "1e3", "ten"])(
	"refuses the threshold %o",
	(lowStockThreshold) => {
		expect(productFormSchema.safeParse({ ...typed, lowStockThreshold }).success).toBe(false);
	},
);
