import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct, changeProduct } from "../support/catalog";
import { SignInScreen } from "../support/SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const card = (page: Page) => ({
	heading: page.getByRole("heading", { level: 1 }),
	sku: page.getByRole("textbox", { name: "SKU" }),
	name: page.getByRole("textbox", { name: "Name" }),
	description: page.getByRole("textbox", { name: "Description" }),
	category: page.getByRole("combobox", { name: "Category" }),
	price: page.getByRole("textbox", { name: "Price" }),
	cost: page.getByRole("textbox", { name: "Cost" }),
	save: page.getByRole("button", { name: "Save details" }),
	saved: page.getByText("Saved", { exact: true }),
	deactivate: page.getByRole("button", { name: "Deactivate product" }),
	activate: page.getByRole("button", { name: "Activate product" }),
	load: page.getByRole("button", { name: "Load current data" }),
});

async function open(page: Page, address: string, role: Role = "warehouse") {
	await page.goto(address);
	await new SignInScreen(page).signIn(await addPerson(role));
	// Not a heading: the sign-in page has one too.
	await expect(page.locator("#content")).toBeVisible();
}

test("opens from the list, changes the price and goes back to the same list", async ({ page }) => {
	const category = await addCategory({ name: ownName("Lampy") });
	const lamp = await addProduct({ name: ownName("Lampa"), category });
	const { heading, name, description, price, cost, save, saved } = card(page);
	await open(page, `/products?search=${lamp.sku}`);
	await page.getByRole("link", { name: lamp.sku }).click();
	await expect(heading).toHaveText(lamp.name);
	await expect(page.getByRole("navigation", { name: "Path" })).toHaveText(
		`WarehouseProducts${lamp.name}`,
	);
	await expect(price).toHaveValue("129.99");
	await expect(save).toBeDisabled();

	const newName = ownName("Lampka");
	await name.fill(`  ${newName} `);
	await description.fill("Metalowa\nCzarna");
	await price.fill("139,5");
	await cost.fill("80");
	await save.click();
	await expect(saved).toBeVisible();
	await expect(heading).toHaveText(newName);
	// The saved amount, not the typed one.
	await expect(price).toHaveValue("139.50");
	await expect(cost).toHaveValue("80.00");
	await expect(save).toBeDisabled();

	// The next change goes with the new version.
	await price.fill("149.99");
	await expect(saved).toHaveCount(0);
	await price.press("Enter");
	await expect(saved).toBeVisible();
	await page.reload();
	await expect(price).toHaveValue("149.99");
	await expect(description).toHaveValue("Metalowa\nCzarna");

	await page.goBack();
	await expect(page).toHaveURL(/search=/);
	await expect(page.getByRole("cell", { name: "149.99 PLN" })).toBeVisible();
});

test("the status and the details save on their own", async ({ page }) => {
	const category = await addCategory({ name: ownName("Lampy") });
	const lamp = await addProduct({ name: "Lampa", category });
	const { price, save, saved, deactivate, activate, load } = card(page);
	await open(page, `/products/${lamp.id}`);
	await price.fill("1");
	await deactivate.click();
	await expect(activate).toBeEnabled();
	await expect(activate).toBeFocused();
	await expect(page.getByText("Inactive", { exact: true })).toHaveCount(2);
	await expect(price).toHaveValue("1");

	await save.click();
	await expect(saved).toBeVisible();
	await activate.click();
	await expect(deactivate).toBeEnabled();
	await expect(load).toHaveCount(0);
	await page.reload();
	await expect(price).toHaveValue("1.00");
	await expect(deactivate).toBeVisible();
});

test("shows refusals at the fields", async ({ page }) => {
	const category = await addCategory({ name: ownName("Lampy") });
	const taken = await addProduct({ name: "Lampa", category });
	const lamp = await addProduct({ name: "Lampa", category });
	const { sku, name, price, save, saved } = card(page);
	await open(page, `/products/${lamp.id}`);

	await name.fill(" ");
	await price.fill("-1");
	await save.click();
	await expect(name).toHaveAccessibleDescription(/This field is required\.$/);
	await expect(name).toBeFocused();

	await name.fill("Lampka");
	await save.click();
	await expect(price).toHaveAccessibleDescription(/out of the allowed range\.$/);
	await expect(price).toBeFocused();

	await price.fill("5");
	await sku.fill(taken.sku.toLowerCase());
	await save.click();
	await expect(sku).toHaveAccessibleDescription(/Another product already has this SKU\.$/);
	await expect(sku).toBeFocused();
	await expect(name).toHaveValue("Lampka");

	await sku.fill(lamp.sku);
	await save.click();
	await expect(saved).toBeVisible();
});

test("two people change the price from the same version", async ({ page }) => {
	const category = await addCategory({ name: ownName("Lampy") });
	const lamp = await addProduct({ name: "Lampa", category });
	const { name, price, save, saved, load, deactivate, activate } = card(page);
	await open(page, `/products/${lamp.id}`);
	await price.fill("149,99");
	await name.fill("Lampka");
	await changeProduct(lamp, { price: { amount: "139.99", currency: "PLN" } });
	await save.click();

	await expect(page.getByRole("alert")).toContainText("What you entered is still here.");
	await expect(price).toHaveValue("149,99");
	await expect(name).toHaveValue("Lampka");
	await load.click();
	await expect(page.getByRole("alert")).toHaveCount(0);
	await expect(price).toHaveValue("139.99");
	await expect(name).toHaveValue("Lampa");
	await price.fill("149,99");
	await save.click();
	await expect(saved).toBeVisible();

	await changeProduct(lamp, { name: "Lampa stojąca" });
	await deactivate.click();
	await expect(page.getByRole("alert")).toContainText("check it before you try again");
	await load.click();
	await expect(name).toHaveValue("Lampa stojąca");
	await deactivate.click();
	await expect(activate).toBeEnabled();
});

test("a product keeps its inactive category, and other inactive ones cannot be chosen", async ({
	page,
}) => {
	const lamps = await addCategory({ name: ownName("Lampy") });
	const chairs = await addCategory({ name: ownName("Krzesła") });
	const old = await addCategory({ name: ownName("Dywany"), inactive: true });
	const lamp = await addProduct({ name: "Lampa", category: lamps });
	await lamps.deactivate();
	const { category, price, save, saved } = card(page);
	await open(page, `/products/${lamp.id}`);

	await expect(category.locator("option:checked")).toHaveText(`${lamps.name} (inactive)`);
	await expect(category.getByRole("option", { name: old.name })).toHaveCount(0);
	await price.fill("5");
	await save.click();
	await expect(saved).toBeVisible();

	await category.selectOption(chairs.name);
	await save.click();
	await expect(saved).toBeVisible();
	await expect(category.locator("option:checked")).toHaveText(chairs.name);
	await expect(category.getByRole("option", { name: lamps.name })).toHaveCount(0);
});

test("sales sees the same data and cannot change it", async ({ page }) => {
	const category = await addCategory({ name: ownName("Lampy") });
	const lamp = await addProduct({ name: "Lampa", category, price: "13840.70", inactive: true });
	await open(page, `/products/${lamp.id}`, "sales");

	const content = page.getByRole("main");
	await expect(content.getByRole("term")).toHaveText([
		"SKU",
		"Name",
		"Description",
		"Category",
		"Price",
		"Cost",
		"VAT",
		"Low stock",
	]);
	await expect(content.getByRole("definition")).toHaveText([
		lamp.sku,
		"Lampa",
		"–",
		category.name,
		"13,840.70 PLN",
		"80.00 PLN",
		"Standard",
		"20",
	]);
	await expect(content.getByText("Inactive", { exact: true })).toBeVisible();
	await expect(content.locator("button, input, select, textarea")).toHaveCount(0);
});

test("a product that does not exist is not found", async ({ page }) => {
	const missing = [randomUUID(), "not-an-identifier", "..%2Faccounts"];
	await open(page, `/products/${missing[0]}`);
	for (const id of missing) {
		const answer = await page.goto(`/products/${id}`);
		expect(answer?.status(), id).toBe(404);
		await expect(card(page).heading).toHaveText("Page not found");
	}
});
