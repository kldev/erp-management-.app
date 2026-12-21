import { expect, test } from "vitest";
import { accountFiltersSchema } from "#/features/accounts/schemas";

test("reads the filters from the address", () => {
	const filters = { search: "ewa", status: "blocked", role: "hr", page: 3 };

	expect(accountFiltersSchema.parse(filters)).toEqual(filters);
	expect(accountFiltersSchema.parse({ search: 123, page: "2" })).toEqual({
		search: "123",
		page: 2,
	});
});

test.each([
	{ status: "deleted" },
	{ role: "owner" },
	{ page: 0 },
	{ page: 1.5 },
	{ page: 10_001 },
	{ page: "two" },
	{ search: "a".repeat(201) },
])("leaves out a wrong value and keeps the others: %o", (wrong) => {
	expect(accountFiltersSchema.parse({ search: "ewa", role: "hr", ...wrong })).toEqual({
		search: "search" in wrong ? undefined : "ewa",
		role: "role" in wrong ? undefined : "hr",
		status: undefined,
		page: undefined,
	});
});
