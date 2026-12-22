import { randomUUID } from "node:crypto";
import type {
	ChangePasswordRequest,
	ChunkAccountResponse,
	CreateAccountRequest,
	CreatedResponse,
	Role,
	SignInRequest,
} from "../../src/api/generated/models";
import { ADMIN, API_URL } from "./settings";

export type Person = { name: string; email: string; password: string };

type NewAccount = { name: string; roles: Role[]; blocked?: boolean };

/** An account nobody signs in to, e.g. a row of a list. */
export async function addAccount({ name, roles, blocked }: NewAccount) {
	const email = `${randomUUID()}@example.com`;
	const admin = await signIn(ADMIN);
	const account: CreateAccountRequest = {
		name,
		email,
		roles,
		temporaryPassword: "temporary-of-row",
	};
	const response = await send(admin, "POST", "/api/accounts", account);
	const { id, version }: CreatedResponse = await response.json();
	if (blocked) {
		await send(admin, "POST", `/api/accounts/${id}/block`, { version });
	}
	return { id, name, email };
}

/** Another administrator changes the roles of this person. */
export async function changeRoles(person: { email: string }, ...roles: Role[]) {
	const { admin, account } = await find(person);
	const { id, version } = account;
	await send(admin, "PUT", `/api/accounts/${id}/roles`, { roles, version });
}

/** Another administrator blocks this person. */
export async function block(person: { email: string }) {
	const { admin, account } = await find(person);
	const { id, version } = account;
	await send(admin, "POST", `/api/accounts/${id}/block`, { version });
}

/** Another administrator changes the name of this person. */
export async function rename(person: { email: string }, name: string) {
	const { admin, account } = await find(person);
	const { id, email, version } = account;
	await send(admin, "PUT", `/api/accounts/${id}`, { name, email, version });
}

async function find({ email }: { email: string }) {
	const admin = await signIn(ADMIN);
	const found = await fetch(`${API_URL}/api/accounts?search=${encodeURIComponent(email)}`, {
		headers: { Cookie: admin },
	});
	const [account] = ((await found.json()) as ChunkAccountResponse).items;
	if (!account) {
		throw new Error(`There is no account of ${email}`);
	}
	return { admin, account };
}

/** A new person who still has the temporary password. Each test has its own. */
export async function addNewcomer(...roles: Role[]): Promise<Person> {
	const email = `ewa.${randomUUID()}@example.com`;
	const person = { name: "Ewa Nowak", email, password: "temporary-of-ewa" };
	const { name, password: temporaryPassword } = person;
	const account: CreateAccountRequest = { name, email, roles, temporaryPassword };
	await send(await signIn(ADMIN), "POST", "/api/accounts", account);
	return person;
}

/** A new person who has already changed the temporary password. */
export async function addPerson(...roles: Role[]): Promise<Person> {
	const newcomer = await addNewcomer(...roles);
	const person = { ...newcomer, password: "password-of-ewa" };
	const change: ChangePasswordRequest = {
		currentPassword: newcomer.password,
		newPassword: person.password,
	};
	await send(await signIn(newcomer), "PUT", "/api/auth/password", change);
	return person;
}

/** Returns the session cookie. */
export async function signIn(credentials: SignInRequest) {
	const response = await send("", "POST", "/api/auth/sign-in", credentials);
	return response.headers.getSetCookie().map((cookie) => cookie.split(";")[0])[0] ?? "";
}

export async function send(
	cookie: string,
	method: string,
	path: string,
	body: object,
	headers: Record<string, string> = {},
) {
	const response = await fetch(API_URL + path, {
		method,
		headers: {
			"Content-Type": "application/json",
			"Sec-Fetch-Site": "same-origin",
			Cookie: cookie,
			...headers,
		},
		body: JSON.stringify(body),
	});
	if (!response.ok) {
		throw new Error(`${method} ${path}: ${response.status} ${await response.text()}`);
	}
	return response;
}
