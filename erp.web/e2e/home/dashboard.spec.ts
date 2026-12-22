import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { addInvoice, OVERDUE } from "../support/invoices";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

/** Each tile with the address of its list. */
const LISTS = {
	"Orders to ship": "/orders?status=pending",
	"Products low on stock": "/products?stock=low",
	"Purchases to approve": "/purchases?status=submitted",
	"Purchases to receive": "/purchases?status=approved",
	"Orders without an invoice": "/orders?invoiced=false",
	"Drafts of invoices": "/invoices?status=draft",
	"Overdue invoices": "/invoices?status=overdue",
	"Invoices without evidence of export": "/invoices?status=no_evidence",
	"Sales this month": "/reports/sales",
};

// Written out by hand, so an accidental change of permissions is noticed here.
const TILES: Record<Role, (keyof typeof LISTS)[]> = {
	administrator: Object.keys(LISTS) as (keyof typeof LISTS)[],
	sales: ["Orders to ship", "Products low on stock", "Overdue invoices"],
	warehouse: ["Products low on stock", "Purchases to receive"],
	purchasing: ["Products low on stock", "Purchases to approve"],
	finance: [
		"Orders without an invoice",
		"Drafts of invoices",
		"Overdue invoices",
		"Invoices without evidence of export",
		"Sales this month",
	],
	hr: [],
};

const tiles = (page: Page) => page.getByRole("region", { name: "Today" }).getByRole("link");
const tile = (page: Page, name: string) => tiles(page).filter({ hasText: name });
const home = (page: Page) =>
	page.getByRole("navigation", { name: "Main" }).getByRole("link", { name: "Home" });

async function open(page: Page, role: Role) {
	await page.goto("/");
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(home(page)).toHaveAttribute("aria-current", "page");
}

for (const [role, names] of Object.entries(TILES) as [Role, (keyof typeof LISTS)[]][]) {
	test(`${role} sees only the own tiles, and they lead to the lists`, async ({ page }) => {
		await open(page, role);
		await expect(tiles(page)).toHaveText(names.map((name) => new RegExp(`^${name}[\\d,.]+`)));
		for (const name of names) {
			await expect(tile(page, name)).toHaveAttribute("href", LISTS[name]);
		}
	});
}

test("a tile opens the list with what it counted", async ({ page }) => {
	const customer = await addCustomer({ name: `Hotel ${randomUUID()}` });
	const { id } = await addInvoice({ customer });
	await open(page, "finance");
	await expect(tile(page, "Overdue invoices")).toContainText("PLN gross");
	await tile(page, "Overdue invoices").click();
	await expect(page.getByRole("table").getByText(OVERDUE.buyerName)).toBeVisible();

	await home(page).click();
	await tile(page, "Drafts of invoices").click();
	await expect(page.getByRole("table").locator(`a[href="/invoices/${id}"]`)).toBeVisible();
});

test("the numbers are new after coming back", async ({ page }) => {
	const customer = await addCustomer({ name: `Hotel ${randomUUID()}` });
	const category = await addCategory({ name: `Lamps ${randomUUID()}` });
	const lamp = await addProduct({ name: "Lamp", category, stock: 100 });
	await open(page, "sales");
	const number = async () =>
		Number((await tile(page, "Orders to ship").innerText()).replace(/\D/g, "") || 0);
	const before = await number();
	const lines = [{ productId: lamp.id, quantity: 1, discount: "" }];
	await Promise.all([1, 2, 3].map(() => addOrder({ customer, lines })));
	// Other tests may ship an order in the meantime, but they mostly add new ones.
	await expect
		.poll(async () => {
			await page.reload();
			return number();
		})
		.toBeGreaterThan(before);
});

test("without the numbers the rest of the page still works", async ({ page }) => {
	await open(page, "sales");
	await page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Categories" })
		.click();
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Categories");
	// The numbers from before are still shown while they are fresh, so the page is loaded anew.
	await page.reload();
	const address = "**/_serverFn/**";
	await page.route(address, (route) => route.abort());
	await home(page).click();

	const today = page.getByRole("region", { name: "Today" });
	await expect(today.getByRole("alert")).toBeVisible();
	await expect(page.getByRole("main").getByRole("link", { name: "Customers" })).toBeVisible();

	await page.unroute(address);
	await today.getByRole("button", { name: "Try again" }).click();
	await expect(tiles(page)).toHaveCount(3);
});
