import { expect, test } from "vitest";
import { productFiltersSchema } from "#/features/catalog/schemas";

const CATEGORY = "0198a1b2-0000-7000-8000-000000000001";

test("reads the filters from the address", () => {
	const filters = { search: "LMP", category: CATEGORY, status: "inactive", page: 3 };

	expect(productFiltersSchema.parse(filters)).toEqual(filters);
	// A SKU may look like a number.
	expect(productFiltersSchema.parse({ search: 123 })).toEqual({ search: "123" });
});

test.each([
	{ category: "lamps" },
	{ category: "../accounts" },
	{ status: "deleted" },
	{ page: 0 },
	{ search: "a".repeat(201) },
])("leaves out a wrong value and keeps the others: %o", (wrong) => {
	const filters = { search: "LMP", category: CATEGORY, status: "active", page: 2 };
	const [name] = Object.keys(wrong);

	expect(productFiltersSchema.parse({ ...filters, ...wrong })).toEqual({
		...filters,
		[String(name)]: undefined,
	});
});
