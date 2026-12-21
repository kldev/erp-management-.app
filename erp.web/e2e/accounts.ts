import { randomUUID } from "node:crypto";
import type {
	ChangePasswordRequest,
	CreateAccountRequest,
	Role,
	SignInRequest,
} from "../src/api/generated/models";
import { ADMIN, API_URL } from "./settings";

export type Person = { name: string; email: string; password: string };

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
async function signIn(credentials: SignInRequest) {
	const response = await send("", "POST", "/api/auth/sign-in", credentials);
	return response.headers.getSetCookie().map((cookie) => cookie.split(";")[0])[0] ?? "";
}

async function send(cookie: string, method: string, path: string, body: object) {
	const response = await fetch(API_URL + path, {
		method,
		headers: {
			"Content-Type": "application/json",
			"Sec-Fetch-Site": "same-origin",
			Cookie: cookie,
		},
		body: JSON.stringify(body),
	});
	if (!response.ok) {
		throw new Error(`${method} ${path}: ${response.status} ${await response.text()}`);
	}
	return response;
}
