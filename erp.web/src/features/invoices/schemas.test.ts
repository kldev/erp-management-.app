import { expect, test } from "vitest";
import { invoiceFiltersSchema } from "#/features/invoices/schemas";

const customerId = "0197a3c0-0000-7000-8000-000000000001";

test("takes the filters from the address", () => {
	const filters = { search: "INV-2026", status: "overdue", customerId, page: 2 };
	expect(invoiceFiltersSchema.parse(filters)).toEqual(filters);
	expect(invoiceFiltersSchema.parse({ status: "paid", search: 12 })).toEqual({
		status: "paid",
		search: "12",
	});
	expect(invoiceFiltersSchema.parse({})).toEqual({});
});

test("leaves out wrong filters and keeps the others", () => {
	expect(
		invoiceFiltersSchema.parse({ search: "a".repeat(201), status: "shipped", customerId, page: 0 }),
	).toEqual({ customerId });
	expect(invoiceFiltersSchema.parse({ customerId: "../accounts" })).toEqual({});
});
