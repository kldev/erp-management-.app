import { expect, test } from "vitest";
import {
	type SupplierValues,
	supplierFiltersSchema,
	supplierFormSchema,
} from "#/features/suppliers/schemas";

test("reads the filters from the address", () => {
	const filters = { search: "Biuro", status: "inactive", page: 3 };

	expect(supplierFiltersSchema.parse(filters)).toEqual(filters);
	expect(supplierFiltersSchema.parse({ search: 1234563218 })).toEqual({ search: "1234563218" });
});

test.each([{ status: "deleted" }, { page: 0 }, { search: "a".repeat(201) }])(
	"leaves out a wrong value and keeps the others: %o",
	(wrong) => {
		const filters = { search: "Biuro", status: "active", page: 2 };
		const [name] = Object.keys(wrong);

		expect(supplierFiltersSchema.parse({ ...filters, ...wrong })).toEqual({
			...filters,
			[String(name)]: undefined,
		});
	},
);

const typed: SupplierValues = {
	name: " Biuro Plus ",
	taxNumber: { country: "PL", number: " 123-456-32-18 " },
	address: { street: "Długa 1", postalCode: "30-001", city: "Kraków", country: "PL" },
	email: "",
	phone: "",
};

test("the texts are sent without spaces around them", () => {
	expect(supplierFormSchema.parse(typed)).toEqual({
		...typed,
		name: "Biuro Plus",
		taxNumber: { country: "PL", number: "123-456-32-18" },
	});
});

test("all missing texts are found at once", () => {
	const empty = {
		...typed,
		name: " ",
		taxNumber: { country: "PL", number: " " },
		address: { street: "", postalCode: " ", city: "", country: "PL" },
	};

	expect(
		supplierFormSchema.safeParse(empty).error?.issues.map(({ path }) => path.join(".")),
	).toEqual(["name", "taxNumber.number", "address.street", "address.postalCode", "address.city"]);
});
