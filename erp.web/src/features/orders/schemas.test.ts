import { expect, test } from "vitest";
import { orderFiltersSchema } from "#/features/orders/schemas";

const customerId = "0197a3c0-0000-7000-8000-000000000001";

test("takes the filters from the address", () => {
	const filters = { search: "SO-2026", status: "shipped", customerId, invoiced: false, page: 2 };
	expect(orderFiltersSchema.parse(filters)).toEqual(filters);
	expect(orderFiltersSchema.parse({ search: 12 })).toEqual({ search: "12" });
	expect(orderFiltersSchema.parse({})).toEqual({});
});

test("leaves out wrong filters and keeps the others", () => {
	expect(
		orderFiltersSchema.parse({
			search: "a".repeat(201),
			status: "draft",
			customerId: "../accounts",
			invoiced: "no",
			page: 0,
		}),
	).toEqual({});
	expect(orderFiltersSchema.parse({ status: "draft", customerId })).toEqual({ customerId });
});
