import { expect, test } from "vitest";
import { customerFiltersSchema } from "#/features/customers/schemas";

test("reads the filters from the address", () => {
	const filters = { search: "Biuro", kind: "company", status: "inactive", page: 3 };

	expect(customerFiltersSchema.parse(filters)).toEqual(filters);
	expect(customerFiltersSchema.parse({ search: 1234563218 })).toEqual({ search: "1234563218" });
});

test.each([{ kind: "shop" }, { status: "deleted" }, { page: 0 }, { search: "a".repeat(201) }])(
	"leaves out a wrong value and keeps the others: %o",
	(wrong) => {
		const filters = { search: "Biuro", kind: "person", status: "active", page: 2 };
		const [name] = Object.keys(wrong);

		expect(customerFiltersSchema.parse({ ...filters, ...wrong })).toEqual({
			...filters,
			[String(name)]: undefined,
		});
	},
);
