import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addCategory, addProduct, deactivateProduct } from "../support/catalog";
import { addPurchase, movePurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";
import { addSupplier, deactivateSupplier } from "../support/suppliers";

onEachDevice((width) => {
	test("the purchases are accessible", async ({ page }) => {
		const supplier = await addSupplier({ name: `Hurt ${randomUUID()} ${"long-".repeat(25)}` });
		const category = await addCategory({ name: `Lamps ${randomUUID()}` });
		const product = await addProduct({ name: "Lamp", category });
		const unitCost = { amount: "99999.99", currency: "PLN" } as const;
		const lines = [{ productId: product.id, quantity: 1000, unitCost }];
		await addPurchase({ supplier, lines });
		for (const status of ["submitted", "approved", "received", "cancelled"] as const) {
			await addPurchase({ supplier, status });
		}
		await page.goto(`/purchases?supplierId=${supplier.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByText("99,999,990.00").filter({ visible: true })).toBeVisible();
		await check(page, "purchases");

		for (const middle of width > 768 ? [768, 1024, 1280] : []) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `purchases at ${middle}`);
		}
	});
	test("the purchase page is accessible", async ({ page }) => {
		const supplier = await addSupplier({ name: `Hurt ${"long-".repeat(30)}` });
		const category = await addCategory({ name: `Lamps ${randomUUID()}` });
		const product = await addProduct({
			name: `Lamp ${"long-".repeat(30)}`,
			sku: randomUUID() + "-X".repeat(2),
			category,
		});
		const unitCost = { amount: "99999.99", currency: "PLN" } as const;
		const lines = [{ productId: product.id, quantity: 1000, unitCost }];
		const purchase = await addPurchase({ supplier, lines });
		await deactivateProduct(product);
		await page.goto(`/purchases/${purchase.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		const submit = page.getByRole("button", { name: "Submit" });
		await expect(submit).toBeVisible();
		await check(page, "draft");
		for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `draft at ${middle}`);
		}

		await submit.click();
		await expect(page.getByRole("alertdialog")).toBeVisible();
		await check(page, "question before submitting", true);
		await page.getByRole("alertdialog").getByRole("button", { name: "Submit" }).click();
		await expect(page.getByRole("alert")).toContainText("no longer sold");
		await check(page, "refused submission");

		await movePurchase(purchase, "cancel");
		await submit.click();
		await page.getByRole("alertdialog").getByRole("button", { name: "Submit" }).click();
		await expect(page.getByRole("alert")).toContainText("in the meantime");
		await check(page, "outdated purchase");

		const own = await addPurchase({
			supplier,
			currency: "EUR",
			status: "submitted",
			lines: [
				{
					productId: (await addProduct({ name: "Lamp", category })).id,
					quantity: 1000,
					unitCost: { ...unitCost, currency: "EUR" },
				},
			],
		});
		await page.goto(`/purchases/${own.id}`);
		await expect(page.getByText("someone else has to approve")).toBeVisible();
		await expect(page.getByText("Net total in PLN")).toBeVisible();
		for (const middle of width > 768 ? [768, width] : [width]) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `large purchase of its author at ${middle}`);
		}
	});
	test("the pages of a new purchase and of a draft are accessible", async ({ page }) => {
		const supplier = await addSupplier({ name: `Hurt ${randomUUID()} ${"long-".repeat(25)}` });
		const category = await addCategory({ name: `Lamps ${randomUUID()}` });
		const product = await addProduct({
			name: `Lamp ${"long-".repeat(30)}`,
			sku: randomUUID() + "-X".repeat(2),
			category,
		});
		await page.goto(`/purchases/new?supplierId=${supplier.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		await expect(page.getByRole("button", { name: /^Remove Hurt/ })).toBeVisible();
		await check(page, "new purchase");
		await page.getByRole("combobox", { name: "Add product" }).fill(product.sku);
		await page.getByRole("listbox").getByRole("option").click();
		await page.getByRole("textbox", { name: "Net unit price" }).fill("9999999,99");
		await page.getByRole("textbox", { name: "Quantity" }).fill("1000000");
		await expect(page.getByText("Someone else has to approve")).toBeVisible();
		await check(page, "large purchase");
		for (const middle of width > 768 ? [768, 1024, 1280, width] : []) {
			await page.setViewportSize({ width: middle, height: 760 });
			await check(page, `large purchase at ${middle}`);
		}
		await page.getByRole("combobox", { name: "Currency" }).selectOption("EUR");
		await expect(page.getByText("At the exchange rate for today")).toBeVisible();
		await check(page, "large purchase in EUR");
		await page.getByRole("textbox", { name: "Net unit price" }).fill("1.234");
		await page.getByRole("textbox", { name: "Quantity" }).fill("0");
		await page.getByRole("button", { name: "Create draft" }).click();
		await expect(page.getByText("Quantity: This value is out")).toBeVisible();
		await check(page, "wrong purchase");
		await page.getByRole("link", { name: "Purchases" }).first().click();
		await expect(page.getByRole("alertdialog")).toBeVisible();
		await check(page, "question before leaving", true);

		const unitCost = { amount: "80.00", currency: "PLN" } as const;
		const lines = [{ productId: product.id, quantity: 1, unitCost }];
		const { id } = await addPurchase({ supplier, lines });
		await deactivateProduct(product);
		await deactivateSupplier(supplier);
		await page.getByRole("button", { name: "Discard" }).click();
		await page.goto(`/purchases/${id}/edit`);
		await expect(page.getByText("This supplier is inactive.")).toBeVisible();
		await check(page, "draft with inactive parts");
	});
});
