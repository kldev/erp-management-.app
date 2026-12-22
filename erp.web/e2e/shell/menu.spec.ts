import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addNewcomer, addPerson } from "../support/accounts";
import { SignInScreen } from "../support/SignInScreen";

// Written out by hand, so an accidental change of permissions is noticed here.
const PAGES: Record<Role, string[]> = {
	administrator: [
		"Orders",
		"Customers",
		"Invoices",
		"Purchases",
		"Suppliers",
		"Products",
		"Categories",
		"Sales",
		"Stock value",
		"Receivables",
		"Accounts",
	],
	sales: ["Orders", "Customers", "Invoices", "Products", "Categories"],
	warehouse: ["Purchases", "Products", "Categories"],
	purchasing: ["Purchases", "Suppliers", "Products", "Categories"],
	finance: ["Orders", "Customers", "Invoices", "Sales", "Stock value", "Receivables"],
	hr: [],
};

const REPORTS = ["Sales", "Stock value", "Receivables"];

const addressOf = (title: string) =>
	(REPORTS.includes(title) ? "/reports/" : "/") + title.toLowerCase().replace(" ", "-");

async function open(page: Page, address: string, ...roles: Role[]) {
	const person = await addPerson(...roles);
	await page.goto(address);
	await new SignInScreen(page).signIn(person);
	return person;
}

for (const [role, pages] of Object.entries(PAGES) as [Role, string[]][]) {
	test(`${role} sees and opens only the allowed pages`, async ({ page }) => {
		await open(page, "/", role);
		const links = page.getByRole("navigation", { name: "Main" }).getByRole("listitem");
		await expect(links).toHaveText(["Home", ...pages]);

		for (const title of PAGES.administrator) {
			const answer = await page.goto(addressOf(title));
			expect(answer?.status()).toBe(200);
			const heading = pages.includes(title) ? title : "You have no access to this page";
			await expect(page.getByRole("heading", { level: 1 })).toHaveText(heading);
		}
	});
}

test("the menu and the path show the current page", async ({ page }) => {
	await open(page, "/", "sales");
	await page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Orders" })
		.click();

	await expect(page).toHaveURL("/orders");
	await expect(page).toHaveTitle("Orders – ERP");
	await expect(page.getByRole("link", { name: "Orders" })).toHaveAttribute("aria-current", "page");
	await expect(page.getByRole("link", { name: "Home" })).not.toHaveAttribute("aria-current");
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText("SalesOrders");
});

test("a folded menu keeps its names for a screen reader and in a hint", async ({ page }) => {
	await open(page, "/", "hr");
	await page.getByRole("button", { name: "Hide menu names" }).click();
	const home = page.getByRole("link", { name: "Home" });
	await home.hover();
	await expect(page.getByText("Home").last()).toBeVisible();
	await page.getByRole("button", { name: "Show menu names" }).click();
	await expect(home).toHaveText("Home");
});

test("an unknown address is not found, for anybody signed in", async ({ page }) => {
	await open(page, "/nothing-here", "finance");
	await expect(page.getByRole("heading", { name: "Page not found" })).toBeVisible();
	await expect(page.getByRole("navigation", { name: "Main" })).toBeVisible();
	expect((await page.reload())?.status()).toBe(404);
});

test("with a temporary password also an unknown address leads to the change", async ({ page }) => {
	const ewa = await addNewcomer("finance");
	await page.goto("/nothing-here");
	await new SignInScreen(page).signIn(ewa);
	await expect(page.getByRole("heading", { name: "Choose your own password" })).toBeVisible();
	await expect(page.getByRole("navigation")).toHaveCount(0);
});

test.describe("on a phone", () => {
	test.use({ viewport: { width: 360, height: 740 } });

	test("the menu opens over the page and closes after a choice", async ({ page }) => {
		await open(page, "/", "sales");
		const menu = page.getByRole("dialog", { name: "Menu" });
		await expect(page.getByRole("navigation", { name: "Main" })).toHaveCount(0);

		await page.getByRole("button", { name: "Open menu" }).click();
		await menu.getByRole("link", { name: "Customers" }).click();

		await expect(page.getByRole("heading", { level: 1 })).toHaveText("Customers");
		await expect(menu).toHaveCount(0);
	});
});
