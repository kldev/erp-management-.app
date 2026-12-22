import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct, adjustStock } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

const section = (page: Page, name: string) => page.getByRole("region", { name, exact: true });
const rows = (page: Page) => page.getByRole("table", { name: "Movements" }).locator("tbody tr");

async function addLamp(stock?: number) {
	const category = await addCategory({ name: `Lampy ${randomUUID()}` });
	return addProduct({ name: "Lampa", category, stock });
}

async function open(page: Page, address: string, role: "sales" | "warehouse" = "sales") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(section(page, "Movements")).toBeVisible();
}

test("shows the stock and what has changed it", async ({ page }) => {
	const lamp = await addLamp(1500);
	await adjustStock(lamp, -1480, "Broken in transport");
	await open(page, `/products/${lamp.id}`);

	await expect(section(page, "Stock")).toContainText("20 pieces");
	await expect(section(page, "Stock")).toContainText("Low stock: 20 or fewer");
	await expect(rows(page)).toHaveCount(2);
	const newest = rows(page).first().getByRole("cell");
	await expect(newest).toHaveText([
		/^\d{1,2} [A-Z][a-z]{2} \d{4}, \d{2}:\d{2}$/,
		"Adjustment",
		"−1,480",
		"20",
		"Broken in transport",
		"Administrator",
	]);
	await expect(rows(page).last()).toContainText("Opening stock");
	await expect(rows(page).last()).toContainText("+1,500");
});

test("a new product has no movements", async ({ page }) => {
	const lamp = await addLamp();
	await open(page, `/products/${lamp.id}`);

	await expect(section(page, "Stock")).toContainText("0 pieces");
	await expect(section(page, "Movements")).toContainText("has not changed yet");
});

test("goes through the pages of movements without leaving them", async ({ page }) => {
	const lamp = await addLamp();
	for (let i = 1; i <= 21; i++) {
		await adjustStock(lamp, i, `Count ${i}`);
	}
	await open(page, `/products/${lamp.id}`);
	const next = page.getByRole("button", { name: "Next" });

	await expect(rows(page)).toHaveCount(20);
	await expect(rows(page).first()).toContainText("Count 21");
	await next.scrollIntoViewIfNeeded();
	await next.click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText("Count 1");
	await expect(page).toHaveURL(/page=2$/);
	await expect(rows(page)).toBeInViewport();

	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await page.goBack();
	await expect(rows(page)).toHaveCount(20);

	await page.goto(`/products/${lamp.id}?page=9`);
	await page.getByRole("button", { name: "First page" }).click();
	await expect(rows(page)).toHaveCount(20);
	await expect(page).not.toHaveURL(/page=/);
});

test("on a phone each movement is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const lamp = await addLamp(5);
	await open(page, `/products/${lamp.id}`);

	const card = page.getByRole("list", { name: "Movements" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of ["Adjustment", "+5", "Stock after: 5", "Opening stock", "Administrator"]) {
		await expect(card).toContainText(text);
	}
});

test("a movement leads to its order, but only a person who may see it", async ({ page }) => {
	const lamp = await addLamp(10);
	const { id, number } = await addOrder({
		customer: await addCustomer({ name: "Biuro" }),
		lines: [{ productId: lamp.id, quantity: 3, discount: "" }],
		status: "cancelled",
	});
	await open(page, `/products/${lamp.id}`, "warehouse");
	await expect(rows(page)).toHaveCount(3);
	await expect(rows(page).nth(0)).toContainText(number);
	await expect(rows(page).nth(1)).toContainText(number);
	await expect(rows(page).nth(2)).toContainText("Opening stock");
	await expect(rows(page).getByRole("link")).toHaveCount(0);

	await page.context().clearCookies();
	await open(page, `/products/${lamp.id}`);
	await rows(page).nth(1).getByRole("link", { name: number }).click();
	await expect(page).toHaveURL(`/orders/${id}`);
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(number);
});
