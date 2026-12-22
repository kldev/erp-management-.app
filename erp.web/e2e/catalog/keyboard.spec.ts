import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { tabTo } from "../support/keyboard";
import { SignInScreen } from "../support/SignInScreen";

test("adds a category and a product and changes them without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const field = (name: string) => page.getByRole("dialog").getByLabel(name);
	const lamps = `Lampy ${randomUUID()}`;
	const lamp = `Lampa ${randomUUID()}`;
	await page.goto("/categories");
	await new SignInScreen(page).signIn(await addPerson("warehouse"));
	await tabTo(page, button("New category"));
	await keyboard.press("Enter");
	await expect(field("Name")).toBeFocused();
	await keyboard.type(lamps);
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(button("New category")).toBeFocused();

	const products = page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Products" });
	await tabTo(page, products);
	await keyboard.press("Enter");
	await tabTo(page, button("New product"));
	await keyboard.press("Enter");
	await expect(field("SKU")).toBeFocused();
	await keyboard.type(randomUUID());
	await keyboard.press("Tab");
	await keyboard.type(lamp);
	await tabTo(page, field("Category"));
	// Typing the name chooses it, as in every select of the browser.
	await keyboard.type(lamps);
	await expect(field("Category").locator("option:checked")).toHaveText(lamps);
	await keyboard.press("Tab");
	await keyboard.type("129,99");
	await keyboard.press("Tab");
	await keyboard.type("80");
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(button("New product")).toBeFocused();

	await tabTo(page, page.getByRole("status").getByRole("link", { name: lamp }));
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(lamp);
	const price = page.getByRole("textbox", { name: "Price" });
	await tabTo(page, price);
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("139.99");
	await keyboard.press("Enter");
	await expect(page.getByText("Saved", { exact: true })).toBeVisible();

	await tabTo(page, button("Adjust stock"));
	await keyboard.press("Enter");
	await expect(field("Change")).toBeFocused();
	await keyboard.type("5");
	await keyboard.press("Tab");
	await keyboard.type("Found");
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(button("Adjust stock")).toBeFocused();
	await expect(page.getByRole("table", { name: "Movements" })).toContainText("Found");

	await tabTo(page, button("Deactivate product"));
	await keyboard.press("Enter");
	await expect(button("Activate product")).toBeFocused();
	await expect(button("Activate product")).toBeEnabled();
	await expect(page.getByText("Inactive", { exact: true })).toHaveCount(2);
});
