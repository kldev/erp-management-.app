import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addPerson } from "../support/accounts";
import {
	addCategory,
	addProduct,
	adjustStock,
	changeProduct,
	renameCategory,
} from "../support/catalog";
import { addCustomer } from "../support/customers";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

onEachDevice((width) => {
	test("the categories are accessible", async ({ page }) => {
		const category = await addCategory({ name: `Lamps ${randomUUID()} ${"long-".repeat(10)}` });
		await addCategory({ name: `Old ${randomUUID()}`, inactive: true });
		await page.goto("/categories");
		await new SignInScreen(page).signIn(ADMIN);
		const rename = page
			.getByRole("button", { name: `Rename ${category.name}` })
			.filter({ visible: true });
		await expect(rename).toBeVisible();
		await check(page, "categories");

		await rename.click();
		await renameCategory(category, `Lights ${randomUUID()}`);
		await page.getByRole("textbox", { name: "Name" }).fill("Lampy");
		await page.getByRole("button", { name: "Save name" }).click();
		await expect(page.getByRole("alert")).toContainText("in the meantime");
		await check(page, "outdated category", true);
	});

	test("the products are accessible", async ({ page }) => {
		const category = await addCategory({ name: `Lamps ${randomUUID()} ${"long-".repeat(10)}` });
		const product = await addProduct({
			name: `Lamp ${"long-".repeat(30)}`,
			sku: randomUUID() + "-X".repeat(2),
			category,
			price: "9999999.99",
			stock: 1_000_000,
		});
		await page.goto(`/products?search=${product.sku}&category=${category.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByText(product.sku).filter({ visible: true })).toBeVisible();
		await check(page, "products");

		// Between a phone and a wide screen the table has fewer columns.
		for (const middle of width > 768 ? [768, 1024, 1280, 1440] : []) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `products at ${middle}`);
		}
	});

	test("the window of a new product is accessible", async ({ page }) => {
		await page.goto("/products");
		await new SignInScreen(page).signIn(ADMIN);
		await page.getByRole("button", { name: "New product" }).click();
		await page.getByRole("button", { name: "Create product" }).click();
		await expect(page.getByText("This field is required.")).toHaveCount(5);
		await check(page, "new product", true);
	});

	test("the product page is accessible", async ({ page }) => {
		const category = await addCategory({ name: `Lamps ${randomUUID()} ${"long-".repeat(10)}` });
		const product = await addProduct({ name: `Lamp ${"long-".repeat(30)}`, category });
		await adjustStock(product, 1_000_000, "a".repeat(200));
		await adjustStock(product, -999_990, "Broken in transport");
		await addOrder({
			customer: await addCustomer({ name: "Biuro" }),
			lines: [{ productId: product.id, quantity: 1, discount: "" }],
		});
		await category.deactivate();
		await page.goto(`/products/${product.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		const price = page.getByRole("textbox", { name: "Price" });
		await expect(price).toBeVisible();
		await expect(page.getByText("Broken in transport").filter({ visible: true })).toBeVisible();
		await check(page, "product");

		await changeProduct(product, { name: "Another lamp" });
		await price.fill("1");
		await page.getByRole("button", { name: "Save details" }).click();
		await expect(page.getByRole("alert")).toContainText("in the meantime");
		await check(page, "outdated product");
	});

	test("the product page without changes is accessible", async ({ page }) => {
		const category = await addCategory({ name: `Lamps ${randomUUID()}` });
		const product = await addProduct({ name: `Lamp ${"long-".repeat(30)}`, category });
		await page.goto(`/products/${product.id}`);
		await new SignInScreen(page).signIn(await addPerson("sales"));
		await expect(page.getByText(product.sku)).toBeVisible();
		await check(page, "product to read");
	});
});
