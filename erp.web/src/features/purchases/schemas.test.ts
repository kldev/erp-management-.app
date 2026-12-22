import { expect, test } from "vitest";
import { purchaseFiltersSchema } from "#/features/purchases/schemas";

const supplierId = "0197a3c0-0000-7000-8000-000000000001";

test("takes the filters from the address", () => {
	const filters = { search: "PO-2026", status: "approved", supplierId, page: 2 };
	expect(purchaseFiltersSchema.parse(filters)).toEqual(filters);
	expect(purchaseFiltersSchema.parse({ search: 12 })).toEqual({ search: "12" });
	expect(purchaseFiltersSchema.parse({})).toEqual({});
});

test("leaves out wrong filters and keeps the others", () => {
	expect(
		purchaseFiltersSchema.parse({
			search: "a".repeat(201),
			status: "shipped",
			supplierId: "../accounts",
			page: 0,
		}),
	).toEqual({});
	expect(purchaseFiltersSchema.parse({ status: "shipped", supplierId })).toEqual({ supplierId });
});
