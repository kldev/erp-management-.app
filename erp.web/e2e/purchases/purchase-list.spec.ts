import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addPurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { addSupplier } from "../support/suppliers";

/** Tests run at once on one database, so each of them looks only for purchases of its own suppliers. */
const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Purchases" }).locator("tbody tr");
/** The first cell of each row. */
const numbersOf = (page: Page) => rows(page).locator("td:first-child");
const searchField = (page: Page) => page.getByRole("searchbox", { name: "Number or supplier" });
const tabs = (page: Page) => page.getByRole("navigation", { name: "Purchases by status" });
const tab = (page: Page, name: string) => tabs(page).getByRole("link", { name });
const currentTab = (page: Page) => tabs(page).locator('[aria-current="page"]');

async function open(page: Page, address: string, role: "purchasing" | "warehouse" = "purchasing") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Purchases");
}

test("shows the newest purchases first and keeps the filters in the address", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const first = await addPurchase({ supplier });
	const second = await addPurchase({ supplier, status: "approved" });
	const third = await addPurchase({ supplier, status: "cancelled" });
	await open(page, "/purchases", "warehouse");

	await searchField(page).fill(supplier.name.toUpperCase());
	await expect(rows(page)).toHaveCount(3);
	await expect(numbersOf(page)).toHaveText([third.number, second.number, first.number]);
	await expect(rows(page).nth(1).getByRole("cell")).toHaveText([
		second.number,
		/^\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}$/,
		supplier.name,
		"Approved",
		"80.00 PLN",
	]);

	await tab(page, "Draft").click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(first.number);
	await expect(page).toHaveURL(/status=draft/);

	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await expect(searchField(page)).toHaveValue(supplier.name.toUpperCase());
	await expect(currentTab(page)).toHaveText("Draft");

	await tab(page, "Received").click();
	await expect(page.getByText("No purchases match these filters.")).toBeVisible();
	await page.getByRole("button", { name: "Clear filters" }).click();
	await expect(page).toHaveURL("/purchases");
	await expect(rows(page).first()).toBeVisible();
});

test("each status has its own view, which keeps the other filters", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const numbers: Record<string, string> = {};
	for (const status of ["draft", "submitted", "approved", "received", "cancelled"] as const) {
		numbers[status] = (await addPurchase({ supplier, status })).number;
	}
	await open(page, `/purchases?supplierId=${supplier.id}`);
	await expect(tabs(page).getByRole("link")).toHaveText([
		"All",
		"Draft",
		"Submitted",
		"Approved",
		"Received",
		"Cancelled",
	]);
	await expect(currentTab(page)).toHaveText(["All"]);
	await expect(rows(page)).toHaveCount(5);

	for (const [name, status] of [
		["Draft", "draft"],
		["Submitted", "submitted"],
		["Approved", "approved"],
		["Received", "received"],
		["Cancelled", "cancelled"],
	] as const) {
		await tab(page, name).click();
		await expect(currentTab(page)).toHaveText([name]);
		await expect(numbersOf(page)).toHaveText([numbers[status] ?? ""]);
	}
	await expect(page.getByText(`Only purchases from ${supplier.name}`)).toBeVisible();

	await page.goBack();
	await expect(currentTab(page)).toHaveText(["Received"]);
	await tab(page, "All").focus();
	await page.keyboard.press("Enter");
	await expect(currentTab(page)).toHaveText(["All"]);
	await expect(rows(page)).toHaveCount(5);
	await expect(page).not.toHaveURL(/status=/);
});

test("finds a purchase by its number and opens it", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const { id, number } = await addPurchase({ supplier });
	await open(page, "/purchases");

	await searchField(page).fill(number.toLowerCase());
	await expect(numbersOf(page)).toHaveText([number]);
	await expect(rows(page)).toContainText(supplier.name);
	await page.getByRole("link", { name: number }).click();
	await expect(page).toHaveURL(`/purchases/${id}`);
});

test("the warehouse sees the purchases of one supplier without its name", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const { number } = await addPurchase({ supplier });
	await open(page, `/purchases?supplierId=${supplier.id}`, "warehouse");

	await expect(page.getByText("Only purchases from one supplier")).toBeVisible();
	await expect(numbersOf(page)).toHaveText([number]);
});

test("shows the purchases of one supplier until the filter is taken off", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const other = await addSupplier({ name: ownName("Fabryka") });
	const { number } = await addPurchase({ supplier });
	await addPurchase({ supplier: other });
	await open(page, `/purchases?supplierId=${supplier.id}`);

	await expect(page.getByText(`Only purchases from ${supplier.name}`)).toBeVisible();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(number);

	await page.getByRole("button", { name: "Show all suppliers" }).click();
	await expect(page).toHaveURL("/purchases");
	await expect(page.getByText("Only purchases from")).toHaveCount(0);
	await searchField(page).fill(other.name);
	// The rows of the first supplier stay for a moment, so their number alone proves nothing.
	await expect(rows(page)).toContainText([other.name]);
});

test("goes through the pages", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const { number } = await addPurchase({ supplier });
	await Promise.all(Array.from({ length: 20 }, () => addPurchase({ supplier })));
	await open(page, `/purchases?supplierId=${supplier.id}`);

	await expect(rows(page)).toHaveCount(20);
	await page.getByRole("button", { name: "Next" }).click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(number);
	await expect(page).toHaveURL(/page=2/);

	await tab(page, "Draft").click();
	await expect(rows(page)).toHaveCount(20);
	await expect(page).not.toHaveURL(/page=/);
});

test("wrong filters in the address are left out", async ({ page }) => {
	const supplier = await addSupplier({ name: ownName("Hurt") });
	await addPurchase({ supplier });
	await open(
		page,
		`/purchases?search=${encodeURIComponent(supplier.name)}&status=shipped&supplierId=1&page=-3`,
	);

	await expect(rows(page)).toHaveCount(1);
	await expect(currentTab(page)).toHaveText("All");
	await expect(page.getByText("Only purchases from")).toHaveCount(0);
});

test("on a phone each purchase is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const supplier = await addSupplier({ name: ownName("Hurt") });
	const { number } = await addPurchase({ supplier, status: "submitted" });
	await open(page, `/purchases?supplierId=${supplier.id}`);

	const card = page.getByRole("list", { name: "Purchases" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of [number, supplier.name, "Submitted", "80.00 PLN"]) {
		await expect(card).toContainText(text);
	}
});

test("on a phone the chosen tab is always in sight", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const supplier = await addSupplier({ name: ownName("Hurt") });
	await open(page, `/purchases?supplierId=${supplier.id}&status=cancelled`);
	await expect(tab(page, "Cancelled")).toBeInViewport({ ratio: 1 });
	await expect(tab(page, "All")).not.toBeInViewport();

	for (const name of ["Received", "Approved", "Submitted", "Draft", "All"]) {
		await tab(page, name).click();
		await expect(currentTab(page)).toHaveText(name);
		await expect(tab(page, name)).toBeInViewport({ ratio: 1 });
	}

	// Turned to the side and back.
	await tab(page, "Cancelled").click();
	await page.setViewportSize({ width: 740, height: 360 });
	await expect(tab(page, "All")).toBeInViewport({ ratio: 1 });
	await page.setViewportSize({ width: 360, height: 740 });
	await expect(tab(page, "Cancelled")).toBeInViewport({ ratio: 1 });
});

for (const role of ["sales", "finance"] as const) {
	test(`${role} has no access to the purchases`, async ({ page }) => {
		await page.goto("/purchases");
		await new SignInScreen(page).signIn(await addPerson(role));
		await expect(page.getByRole("heading", { level: 1 })).toHaveText(
			"You have no access to this page",
		);
	});
}
