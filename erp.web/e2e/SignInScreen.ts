import type { Page } from "@playwright/test";

export class SignInScreen {
	readonly email;
	readonly password;
	readonly submit;

	constructor(readonly page: Page) {
		this.email = page.getByLabel("E-mail");
		this.password = page.getByLabel("Password");
		this.submit = page.getByRole("button", { name: "Sign in" });
	}

	async signIn(person: { email: string; password: string }) {
		await this.email.fill(person.email);
		await this.password.fill(person.password);
		await this.submit.click();
	}
}

/** The menu with the person's name, below all pages. */
export async function openUserMenu(page: Page) {
	await page.getByRole("button", { name: "your account" }).click();
}

export async function signOut(page: Page) {
	await openUserMenu(page);
	await page.getByRole("menuitem", { name: "Sign out" }).click();
}
