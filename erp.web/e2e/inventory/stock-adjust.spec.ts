import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import type { Role } from "../../src/api/generated/models";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct, adjustStock } from "../support/catalog";
import { SignInScreen } from "../support/SignInScreen";

const rows = (page: Page) => page.getByRole("table", { name: "Movements" }).locator("tbody tr");
const stock = (page: Page) => page.getByRole("region", { name: "Stock", exact: true });
const opener = (page: Page) => stock(page).getByRole("button", { name: "Adjust stock" });

const window = (page: Page) => {
	const dialog = page.getByRole("dialog", { name: "Adjust stock" });
	return {
		dialog,
		change: dialog.getByRole("textbox", { name: "Change" }),
		reason: dialog.getByRole("textbox", { name: "Reason" }),
		save: dialog.getByRole("button", { name: "Adjust stock" }),
	};
};

async function openLamp(
	page: Page,
	{ stock, role = "warehouse" }: { stock?: number; role?: Role },
) {
	const category = await addCategory({ name: `Lampy ${randomUUID()}` });
	const lamp = await addProduct({ name: "Lampa", category, stock });
	await page.goto(`/products/${lamp.id}`);
	await new SignInScreen(page).signIn(await addPerson(role));
	await expect(page.getByRole("region", { name: "Movements" })).toBeVisible();
	return lamp;
}

test("a warehouse keeper adjusts the stock with the keyboard", async ({ page }) => {
	const { dialog, change, reason } = window(page);
	await openLamp(page, {});
	await opener(page).press("Enter");
	await expect(change).toBeFocused();
	await page.keyboard.type("100");
	await expect(change).toHaveAccessibleDescription("Stock: 0 → 100");
	await page.keyboard.press("Tab");
	await page.keyboard.type("Opening stock");
	await page.keyboard.press("Enter");
	await expect(dialog).toHaveCount(0);
	await expect(opener(page)).toBeFocused();
	await expect(stock(page)).toContainText("100 pieces");

	await page.keyboard.press("Enter");
	await expect(change).toHaveValue("");
	await change.fill("-30");
	await expect(change).toHaveAccessibleDescription("Stock: 100 → 70");
	await reason.fill("Broken in transport");
	await reason.press("Enter");
	await expect(dialog).toHaveCount(0);
	await expect(stock(page)).toContainText("70 pieces");
	await expect(rows(page)).toHaveCount(2);
	await expect(rows(page).first()).toContainText("−3070Broken in transport");
	await expect(rows(page).last()).toContainText("+100100Opening stock");
});

test("a refusal shows the current stock and keeps what was typed", async ({ page }) => {
	const { dialog, change, reason, save } = window(page);
	const lamp = await openLamp(page, { stock: 10 });
	await opener(page).click();
	await save.click();
	await expect(change).toHaveAccessibleDescription(/This field is required\.$/);
	await expect(reason).toHaveAccessibleDescription(/Write why the stock is different\.$/);
	await expect(change).toBeFocused();

	await change.fill("0");
	await reason.fill("Lost");
	await save.click();
	await expect(change).toHaveAccessibleDescription(/out of the allowed range\.$/);

	await change.fill("-8");
	await expect(change).toHaveAccessibleDescription(/10 → 2/);
	await adjustStock(lamp, -5, "Broken");
	await save.click();
	await expect(change).toHaveAccessibleDescription(/5 → −3 There are not that many pieces/);
	await expect(change).toBeFocused();
	await expect(change).toHaveValue("-8");
	await expect(reason).toHaveValue("Lost");

	await change.fill("-5");
	await save.click();
	await expect(dialog).toHaveCount(0);
	await expect(stock(page)).toContainText("0 pieces");
	await expect(rows(page)).toHaveCount(3);
});

test("a lost answer warns that the stock may have changed", async ({ page }) => {
	const { dialog, change, reason, save } = window(page);
	await openLamp(page, { stock: 10 });
	await page.route("**/_serverFn/**", async (route) => {
		if (route.request().method() === "POST") {
			await route.fetch();
			await route.abort();
		} else {
			await route.continue();
		}
	});
	await opener(page).click();
	await change.fill("-1");
	await reason.fill("Lost");
	await save.click();

	await expect(dialog.getByRole("alert")).toContainText("Check the movements before you try again");
	await expect(change).toHaveAccessibleDescription(/9 → 8/);
	await expect(change).toHaveValue("-1");
});

test("an adjustment leaves the typed details alone", async ({ page }) => {
	const { dialog, change, reason, save } = window(page);
	await openLamp(page, {});
	const price = page.getByRole("textbox", { name: "Price" });
	await price.fill("139,99");
	await opener(page).click();
	await change.fill("5");
	await reason.fill("Found");
	await save.click();
	await expect(dialog).toHaveCount(0);
	await expect(stock(page)).toContainText("5 pieces");
	await expect(price).toHaveValue("139,99");

	// The version is the same, so the details still save.
	await page.getByRole("button", { name: "Save details" }).click();
	await expect(page.getByText("Saved", { exact: true })).toBeVisible();
});

test("typed text is not lost without a question", async ({ page }) => {
	const { dialog, change } = window(page);
	await openLamp(page, {});
	await opener(page).click();
	await change.fill("5");
	await page.keyboard.press("Escape");
	await page.getByRole("button", { name: "Keep editing" }).click();
	await expect(change).toHaveValue("5");
	await page.keyboard.press("Escape");
	await page.getByRole("button", { name: "Discard" }).click();
	await expect(dialog).toHaveCount(0);
});

test("sales does not get the button", async ({ page }) => {
	await openLamp(page, { stock: 5, role: "sales" });
	await expect(stock(page)).toContainText("5 pieces");
	await expect(opener(page)).toHaveCount(0);
});
