import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { check, onEachDevice } from "../support/accessibility";
import { addCategory, addProduct } from "../support/catalog";
import { SignInScreen } from "../support/SignInScreen";
import { ADMIN } from "../support/settings";

onEachDevice(() => {
	test("the window of an adjustment is accessible", async ({ page }) => {
		const category = await addCategory({ name: `Lamps ${randomUUID()}` });
		const product = await addProduct({ name: "Lamp", category });
		await page.goto(`/products/${product.id}`);
		await new SignInScreen(page).signIn(ADMIN);
		await page.getByRole("button", { name: "Adjust stock" }).click();
		const dialog = page.getByRole("dialog");
		await dialog.getByRole("button", { name: "Adjust stock" }).click();
		await expect(dialog.getByText("Write why the stock is different.")).toBeVisible();
		await check(page, "adjustment", true);
	});
});
