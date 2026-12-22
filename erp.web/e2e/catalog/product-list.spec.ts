import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { SignInScreen } from "../support/SignInScreen";

/** Tests run at once on one database, so each of them looks only for names of its own. */
const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Products" }).locator("tbody tr");
const searchField = (page: Page) => page.getByRole("searchbox", { name: "SKU or name" });

async function open(page: Page, address: string) {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson("sales"));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Products");
}

test("shows the products and keeps the filters in the address", async ({ page }) => {
	// Wide enough for all the columns.
	await page.setViewportSize({ width: 1440, height: 760 });
	const name = ownName("Lampa");
	const lamps = await addCategory({ name: ownName("Lampy") });
	const old = await addCategory({ name: ownName("Stare") });
	const desk = await addProduct({
		name: `A ${name}`,
		category: lamps,
		price: "13840.70",
		stock: 1500,
	});
	await addProduct({ name: `B ${name}`, category: lamps, inactive: true });
	await addProduct({ name: `C ${name}`, category: old });
	await open(page, "/products");

	await searchField(page).fill(name.toUpperCase());
	await expect(rows(page)).toHaveCount(3);
	await expect(rows(page).first().getByRole("cell")).toHaveText([
		desk.sku,
		desk.name,
		lamps.name,
		"1,500",
		"13,840.70 PLN",
		"80.00 PLN",
		"Standard",
		"Active",
	]);

	await page.getByLabel("Category").selectOption(lamps.name);
	await expect(rows(page)).toHaveCount(2);
	await page.getByLabel("Status").selectOption("Inactive");
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(`B ${name}`);
	await expect(page).toHaveURL(new RegExp(`category=${lamps.id}.*status=inactive`));

	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await expect(searchField(page)).toHaveValue(name.toUpperCase());
	await expect(page.getByLabel("Category")).toHaveValue(lamps.id);
	await expect(page.getByLabel("Status")).toHaveValue("inactive");

	await page.getByLabel("Category").selectOption(old.name);
	await expect(page.getByText("No products match these filters.")).toBeVisible();
	await page.getByRole("button", { name: "Clear filters" }).click();
	await expect(page).toHaveURL("/products");
	await expect(searchField(page)).toHaveValue("");
	await expect(rows(page).first()).toBeVisible();
});

test("marks low stock and finds it", async ({ page }) => {
	const name = ownName("Lampa");
	const category = await addCategory({ name: ownName("Lampy") });
	// The threshold is 20.
	await addProduct({ name: `A ${name}`, category, stock: 21 });
	await addProduct({ name: `B ${name}`, category, stock: 20 });
	await addProduct({ name: `C ${name}`, category, inactive: true });
	await open(page, `/products?search=${encodeURIComponent(name)}`);
	const stock = (row: number) => rows(page).nth(row).getByRole("cell").nth(3);

	await expect(stock(0)).toHaveText("21");
	await expect(stock(1)).toHaveText("Low20");
	await expect(stock(2)).toHaveText("Low0");

	await page.getByLabel("Stock").selectOption("Low");
	await expect(rows(page)).toHaveCount(2);
	await expect(page).toHaveURL(/stock=low/);
	await page.getByLabel("Status").selectOption("Active");
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(`B ${name}`);

	await page.reload();
	await expect(rows(page)).toHaveCount(1);
	await expect(page.getByLabel("Stock")).toHaveValue("low");
});

test("searches by the SKU and goes through the pages", async ({ page }) => {
	const category = await addCategory({ name: ownName("Krzesła") });
	const prefix = `KRZ-${randomUUID().slice(0, 8)}`;
	const numbers = Array.from({ length: 21 }, (_, i) => String(i + 1).padStart(2, "0"));
	await Promise.all(
		numbers.map((number) =>
			addProduct({ name: `Krzesło ${number}`, sku: `${prefix}-${number}`, category }),
		),
	);
	await open(page, `/products?search=${prefix.toLowerCase()}`);

	await expect(rows(page)).toHaveCount(20);
	await page.getByRole("button", { name: "Next" }).click();
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(`${prefix}-21`);
	await expect(page).toHaveURL(/page=2/);

	await page.getByLabel("Category").selectOption(category.name);
	await expect(rows(page)).toHaveCount(20);
	await expect(page).not.toHaveURL(/page=/);
});

test("wrong filters in the address are left out", async ({ page }) => {
	const category = await addCategory({ name: ownName("Biurka") });
	const { sku } = await addProduct({ name: "Biurko", category });
	await open(page, `/products?search=${sku}&category=desks&status=deleted&stock=high&page=-3`);

	await expect(rows(page)).toHaveCount(1);
	await expect(page.getByLabel("Category")).toHaveValue("");
	await expect(page.getByLabel("Status")).toHaveValue("");
	await expect(page.getByLabel("Stock")).toHaveValue("");
});

test("an inactive category stays in the filter", async ({ page }) => {
	const category = await addCategory({ name: ownName("Dywany") });
	const { sku } = await addProduct({ name: "Dywan", category });
	await category.deactivate();
	await open(page, "/products");

	await page.getByLabel("Category").selectOption(`${category.name} (inactive)`);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page)).toContainText(sku);
});

test("on a phone each product is a card", async ({ page }) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const category = await addCategory({ name: ownName("Regały") });
	const { sku } = await addProduct({ name: "Regał", category, price: "1250.00" });
	await open(page, `/products?search=${sku}`);

	const card = page.getByRole("list", { name: "Products" }).getByRole("listitem");
	await expect(card).toHaveCount(1);
	for (const text of ["Regał", sku, "1,250.00 PLN", "Active", "Low0"]) {
		await expect(card).toContainText(text);
	}
});

test("a very wide screen does not pull the columns apart", async ({ page }) => {
	await page.setViewportSize({ width: 2560, height: 1000 });
	const category = await addCategory({ name: `Lampy ${randomUUID()}` });
	const lamp = await addProduct({ name: "Lampa", category });
	await page.goto(`/products?search=${lamp.sku}`);
	await new SignInScreen(page).signIn(await addPerson("warehouse"));
	const table = await page.getByRole("table", { name: "Products" }).boundingBox();
	const add = await page.getByRole("button", { name: "New product" }).boundingBox();
	expect(table?.width).toBeLessThanOrEqual(1280);
	// The button ends where the table does.
	expect((add?.x ?? 0) + (add?.width ?? 0)).toBeCloseTo((table?.x ?? 0) + (table?.width ?? 0), 0);
});
