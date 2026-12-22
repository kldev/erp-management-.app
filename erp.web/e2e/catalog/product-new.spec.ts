import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { SignInScreen } from "../support/SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const rows = (page: Page) => page.getByRole("table", { name: "Products" }).locator("tbody tr");
const opener = (page: Page) => page.getByRole("button", { name: "New product" });

const window = (page: Page) => {
	const dialog = page.getByRole("dialog", { name: "New product" });
	return {
		dialog,
		sku: dialog.getByLabel("SKU"),
		name: dialog.getByLabel("Name"),
		description: dialog.getByLabel("Description"),
		category: dialog.getByLabel("Category"),
		price: dialog.getByLabel("Price"),
		cost: dialog.getByLabel("Cost"),
		vat: dialog.getByLabel("VAT"),
		threshold: dialog.getByLabel("Low stock"),
		create: dialog.getByRole("button", { name: "Create product" }),
	};
};

async function open(page: Page, role: Role) {
	await page.goto("/products");
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Products");
}

test("a warehouse keeper adds a product", async ({ page }) => {
	// Wide enough for all the columns of the list.
	await page.setViewportSize({ width: 1440, height: 760 });
	const lamps = await addCategory({ name: ownName("Lampy") });
	const product = { sku: `LMP-${randomUUID().slice(0, 8)}`, name: ownName("Lampa biurkowa") };
	const { dialog, vat, threshold, ...fields } = window(page);
	await open(page, "warehouse");
	await opener(page).click();
	await expect(fields.sku).toBeFocused();

	await fields.sku.fill(product.sku);
	await fields.name.fill(product.name);
	await fields.description.fill("Metalowa\nCzarna");
	await fields.category.selectOption(lamps.name);
	// A comma and a dot mean the same.
	await fields.price.fill("1249,99");
	await fields.cost.fill("80.5");
	await vat.selectOption("Reduced");
	await threshold.fill("20");
	await fields.create.click();

	await expect(dialog).toHaveCount(0);
	await expect(page.getByText(`The product ${product.name} has been created.`)).toBeVisible();
	await expect(page.getByRole("status").getByRole("link", { name: product.name })).toBeVisible();
	await page.getByRole("searchbox").fill(product.sku);
	await expect(rows(page)).toHaveCount(1);
	await expect(rows(page).getByRole("cell")).toHaveText([
		product.sku,
		product.name,
		lamps.name,
		"Low0",
		"1,249.99 PLN",
		"80.50 PLN",
		"Reduced",
		"Active",
	]);
});

test("shows each refusal at its field and keeps what was typed", async ({ page }) => {
	const lamps = await addCategory({ name: ownName("Lampy") });
	const taken = await addProduct({ name: "Lampa", category: lamps });
	const { dialog, sku, name, category, price, cost, threshold, create } = window(page);
	await open(page, "warehouse");
	await opener(page).click();

	await threshold.fill("2.5");
	await create.click();
	await expect(dialog.getByText("This field is required.")).toHaveCount(5);
	await expect(threshold).toHaveAccessibleDescription(/This value has a wrong format\.$/);
	await expect(sku).toBeFocused();

	await sku.fill("LMP 001");
	await name.fill("Lampa");
	await category.selectOption(lamps.name);
	await price.fill("129.990");
	await cost.fill("80 zł");
	await threshold.fill("1000001");
	await create.click();
	await expect(sku).toHaveAccessibleDescription(/This value has a wrong format\.$/);
	await expect(price).toHaveAccessibleDescription(/This value is out of the allowed range\.$/);
	await expect(cost).toHaveAccessibleDescription(/This value has a wrong format\.$/);
	await expect(threshold).toHaveAccessibleDescription(/This value is out of the allowed range\.$/);
	await expect(sku).toBeFocused();

	await sku.fill(taken.sku.toLowerCase());
	await price.fill("129,99");
	await cost.fill("80");
	await threshold.fill("0");
	await create.click();
	await expect(sku).toHaveAccessibleDescription(/Another product already has this SKU\.$/);
	await expect(price).toHaveValue("129,99");
	await expect(category).toHaveValue(lamps.id);

	// Somebody deactivates the category while the window is open.
	await sku.fill(randomUUID());
	await lamps.deactivate();
	await create.click();
	await expect(category).toHaveAccessibleDescription(
		"This category is inactive. Choose another one.",
	);
	await expect(category).toBeFocused();
});

test("only active categories can be chosen", async ({ page }) => {
	const active = await addCategory({ name: ownName("Krzesła") });
	const inactive = await addCategory({ name: ownName("Dywany"), inactive: true });
	const { dialog, category } = window(page);
	await open(page, "warehouse");
	await opener(page).click();

	await expect(category.getByRole("option", { name: active.name })).toHaveCount(1);
	await expect(category.getByRole("option", { name: inactive.name })).toHaveCount(0);

	// A choice counts as something typed.
	await category.selectOption(active.name);
	await page.keyboard.press("Escape");
	await page.getByRole("button", { name: "Discard" }).click();
	await expect(dialog).toHaveCount(0);
	await expect(opener(page)).toBeFocused();
});

test("sales cannot add a product", async ({ page }) => {
	await open(page, "sales");
	await expect(page.getByRole("searchbox")).toBeVisible();
	await expect(opener(page)).toHaveCount(0);
});
