import type {
	ChangeSupplierPhoneRequest,
	CreatedResponse,
	CreateSupplierRequest,
	SupplierResponse,
} from "../../src/api/generated/models";
import { send, signIn } from "./accounts";
import { newTaxNumber } from "./customers";
import { ADMIN, API_URL } from "./settings";

type NewSupplier = Partial<CreateSupplierRequest> & { name: string; inactive?: boolean };

export async function addSupplier({ inactive, ...given }: NewSupplier) {
	const admin = await signIn(ADMIN);
	const supplier: CreateSupplierRequest = {
		taxNumber: newTaxNumber(),
		email: "",
		phone: "",
		address: { street: "Długa 1", postalCode: "30-001", city: "Kraków", country: "PL" },
		...given,
	};
	const response = await send(admin, "POST", "/api/suppliers", supplier);
	const { id, version }: CreatedResponse = await response.json();
	if (inactive) {
		await send(admin, "POST", `/api/suppliers/${id}/deactivate`, { version });
	}
	return { id, ...supplier };
}

/** Somebody else changes the phone, and with it the version. */
export async function changeSupplierPhone({ id }: { id: string }, phone: string) {
	const admin = await signIn(ADMIN);
	const found = await fetch(`${API_URL}/api/suppliers/${id}`, { headers: { Cookie: admin } });
	const { version }: SupplierResponse = await found.json();
	const change: ChangeSupplierPhoneRequest = { phone, version };
	await send(admin, "PUT", `/api/suppliers/${id}/phone`, change);
}

export async function deactivateSupplier({ id }: { id: string }, version = 1) {
	await send(await signIn(ADMIN), "POST", `/api/suppliers/${id}/deactivate`, { version });
}
