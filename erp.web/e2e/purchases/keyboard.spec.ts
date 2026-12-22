import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { tabTo } from "../support/keyboard";
import { addPurchase } from "../support/purchases";
import { SignInScreen } from "../support/SignInScreen";
import { addSupplier } from "../support/suppliers";

test("goes through the statuses without a mouse, also when the tabs do not fit", async ({
	page,
}) => {
	await page.setViewportSize({ width: 360, height: 740 });
	const supplier = await addSupplier({ name: `Hurt ${randomUUID()}` });
	const { number } = await addPurchase({ supplier, status: "cancelled" });
	await page.goto(`/purchases?supplierId=${supplier.id}`);
	await new SignInScreen(page).signIn(await addPerson("purchasing"));

	const cancelled = page.getByRole("link", { name: "Cancelled" });
	await tabTo(page, cancelled);
	await expect(cancelled).toBeInViewport({ ratio: 1 });
	await page.keyboard.press("Enter");
	await expect(cancelled).toHaveAttribute("aria-current", "page");
	await expect(cancelled).toBeFocused();
	await expect(page.getByRole("list", { name: "Purchases" })).toContainText(number);
});
