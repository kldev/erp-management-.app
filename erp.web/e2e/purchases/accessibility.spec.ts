import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addCategory, addProduct } from "../support/catalog";
import { addPurchase } from "../support/purchases";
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
});
