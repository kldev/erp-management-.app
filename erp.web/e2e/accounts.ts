import { randomUUID } from "node:crypto";
import type {
	ChangePasswordRequest,
	CreateAccountRequest,
	Role,
	SignInRequest,
} from "../src/api/generated/models";
import { ADMIN, API_URL } from "./settings";

export type Person = { name: string; email: string; password: string };

/** A new person who has already changed the temporary password. Each test has its own. */
export async function addPerson(...roles: Role[]): Promise<Person> {
	const email = `ewa.${randomUUID()}@example.com`;
	const person = { name: "Ewa Nowak", email, password: "password-of-ewa" };
	const temporaryPassword = "temporary-of-ewa";
	const account: CreateAccountRequest = { name: person.name, email, roles, temporaryPassword };
	await send(await signIn(ADMIN), "POST", "/api/accounts", account);
	const change: ChangePasswordRequest = {
		currentPassword: temporaryPassword,
		newPassword: person.password,
	};
	await send(
		await signIn({ email, password: temporaryPassword }),
		"PUT",
		"/api/auth/password",
		change,
	);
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
