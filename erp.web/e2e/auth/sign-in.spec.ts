import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { SignInScreen, signOut } from "../support/SignInScreen";

const REFUSAL = /^Sign-in failed\. Check the e-mail and password\./;

test("signs in, returns to the opened address and signs out", async ({ page }) => {
	const ewa = await addPerson("finance", "sales");
	const screen = new SignInScreen(page);

	await page.goto("/?from=mail");
	await expect(page).toHaveURL(/\/sign-in\?redirect=/);
	await screen.signIn(ewa);

	await expect(page).toHaveURL("/?from=mail");
	await expect(page.getByRole("heading", { name: ewa.name })).toBeVisible();
	await expect(page.getByRole("main").getByText("Finance, Sales")).toBeVisible();

	await page.goto("/sign-in");
	await expect(page).toHaveURL("/");

	await signOut(page);
	await expect(page).toHaveURL("/sign-in");
	await page.goBack();
	await expect(screen.submit).toBeVisible();
	await expect(page.getByText(ewa.name)).toHaveCount(0);
});

test("refuses a wrong password and an unknown person with the same text", async ({ page }) => {
	const ewa = await addPerson("finance");
	const screen = new SignInScreen(page);
	await page.goto("/sign-in");

	await screen.signIn({ email: ewa.email, password: "wrong" });
	await expect(page.getByRole("alert")).toHaveText(REFUSAL);
	await expect(screen.password).toHaveValue("");
	await expect(screen.password).toBeFocused();
	const text = await page.getByRole("alert").innerText();

	await page.reload();
	await screen.signIn({ email: `nobody.${ewa.email}`, password: "wrong" });
	await expect(page.getByRole("alert")).toHaveText(text);

	await screen.signIn(ewa);
	await expect(page.getByRole("heading", { name: ewa.name })).toBeVisible();
});

test("asks for both fields before sending anything", async ({ page }) => {
	const screen = new SignInScreen(page);
	await page.goto("/sign-in");

	await expect(async () => {
		await screen.submit.click();
		await expect(page.getByText("This field is required.")).toHaveCount(2, { timeout: 500 });
	}).toPass();
});

test("a session that ends during work leads to sign-in and back", async ({ page, context }) => {
	const ewa = await addPerson("finance");
	const screen = new SignInScreen(page);
	await page.goto("/");
	await screen.signIn(ewa);
	const heading = page.getByRole("heading", { name: ewa.name });
	await expect(heading).toBeVisible();

	await context.clearCookies();
	await signOut(page);

	await expect(page.getByText("Your session has ended. Sign in to continue.")).toBeVisible();
	await screen.signIn(ewa);
	await expect(page).toHaveURL("/");
	await expect(heading).toBeVisible();
});

for (const address of ["//evil.example", "/%5Cevil.example", "/.//evil.example"]) {
	test(`does not return to ${address}`, async ({ page }) => {
		const ewa = await addPerson("finance");
		await page.goto(`/sign-in?redirect=${address}`);
		await new SignInScreen(page).signIn(ewa);

		await expect(page.getByRole("heading", { name: ewa.name })).toBeVisible();
		await expect(page).toHaveURL("/");
	});
}

test("text typed before the script loads is sent", async ({ page }) => {
	const ewa = await addPerson("finance");
	const screen = new SignInScreen(page);
	let load = () => {};
	const typed = new Promise<void>((resolve) => {
		load = resolve;
	});
	await page.route(/\.js$/, async (route) => {
		await typed;
		await route.continue();
	});
	await page.goto("/sign-in", { waitUntil: "commit" });
	await screen.email.fill(ewa.email);
	await screen.password.fill(ewa.password);
	load();
	await page.waitForLoadState("networkidle");

	await screen.submit.click();

	await expect(page.getByRole("heading", { name: ewa.name })).toBeVisible();
});

test.describe("without scripts", () => {
	test.use({ javaScriptEnabled: false });

	test("the password does not get into the address", async ({ page }) => {
		const addresses: string[] = [];
		page.on("request", (request) => addresses.push(request.url()));
		await page.goto("/sign-in");
		await new SignInScreen(page).signIn({ email: "ewa@example.com", password: "very-secret" });
		await page.waitForLoadState();

		expect(addresses.length).toBeGreaterThan(1);
		expect(addresses.join()).not.toContain("very-secret");
	});
});
