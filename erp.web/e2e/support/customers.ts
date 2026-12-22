import { randomInt } from "node:crypto";
import type {
	ChangeCustomerRequest,
	CreateCustomerRequest,
	CreatedResponse,
	CustomerResponse,
} from "../../src/api/generated/models";
import { send, signIn } from "./accounts";
import { ADMIN, API_URL } from "./settings";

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

/** Somebody else changes some of the data. */
export async function changeCustomer({ id }: { id: string }, data: Partial<ChangeCustomerRequest>) {
	const admin = await signIn(ADMIN);
	const found = await fetch(`${API_URL}/api/customers/${id}`, { headers: { Cookie: admin } });
	const customer: CustomerResponse = await found.json();
	const { kind, name, taxNumber, address, email, phone, version } = customer;
	const change: ChangeCustomerRequest = {
		...{ kind, name, taxNumber, address, email, phone, version },
		...data,
	};
	await send(admin, "PUT", `/api/customers/${id}`, change);
}
