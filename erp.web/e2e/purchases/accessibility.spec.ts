import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addCategory, addProduct, deactivateProduct } from "../support/catalog";
import { addPurchase, movePurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";
import { addSupplier } from "../support/suppliers";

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
			status: "submitted",
			lines: [
				{ productId: (await addProduct({ name: "Lamp", category })).id, quantity: 1000, unitCost },
			],
		});
		await page.goto(`/purchases/${own.id}`);
		await expect(page.getByText("someone else has to approve")).toBeVisible();
		await check(page, "large purchase of its author");
	});
});
