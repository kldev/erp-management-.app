import { randomInt } from "node:crypto";
import type { CreateCustomerRequest, CreatedResponse } from "../src/api/generated/models";
import { send, signIn } from "./accounts";
import { ADMIN } from "./settings";

type NewCustomer = Partial<CreateCustomerRequest> & { name: string; inactive?: boolean };

/** A German number, because it has no check digit to count. Every company needs its own. */
export const newTaxNumber = () => ({
	country: "DE" as const,
	number: String(randomInt(1e8, 1e9)),
});

/** A company, unless the kind says otherwise. */
export async function addCustomer({ inactive, ...given }: NewCustomer) {
	const admin = await signIn(ADMIN);
	const customer: CreateCustomerRequest = {
		kind: "company",
		taxNumber: given.kind === "person" ? null : newTaxNumber(),
		email: "",
		phone: "",
		address: { street: "Długa 1", postalCode: "30-001", city: "Kraków", country: "PL" },
		...given,
	};
	const response = await send(admin, "POST", "/api/customers", customer);
	const { id, version }: CreatedResponse = await response.json();
	if (inactive) {
		await send(admin, "POST", `/api/customers/${id}/deactivate`, { version });
	}
	return { id, ...customer };
}
