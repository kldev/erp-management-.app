import { expect, test } from "vitest";
import {
	type CustomerValues,
	customerFiltersSchema,
	customerFormSchema,
} from "#/features/customers/schemas";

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

const typed: CustomerValues = {
	kind: "company",
	name: " Biuro Plus ",
	taxNumber: { country: "PL", number: " 123-456-32-18 " },
	address: { street: "Długa 1", postalCode: "30-001", city: "Kraków", country: "PL" },
	email: "",
	phone: "",
};

test("a company is sent with its tax number", () => {
	expect(customerFormSchema.parse(typed)).toEqual({
		...typed,
		name: "Biuro Plus",
		taxNumber: { country: "PL", number: "123-456-32-18" },
	});
});

test("a person is sent without the tax number typed before", () => {
	expect(customerFormSchema.parse({ ...typed, kind: "person" }).taxNumber).toBeNull();
});

test("all missing texts are found at once", () => {
	const empty = { street: "", postalCode: " ", city: "", country: "PL" } as const;
	const missing = (kind: "company" | "person") =>
		customerFormSchema
			.safeParse({
				...typed,
				kind,
				name: " ",
				taxNumber: { country: "PL", number: " " },
				address: empty,
			})
			.error?.issues.map(({ path }) => path.join("."));
	const both = ["name", "address.street", "address.postalCode", "address.city"];

	expect(missing("company")).toEqual([...both, "taxNumber.number"]);
	expect(missing("person")).toEqual(both);
});
