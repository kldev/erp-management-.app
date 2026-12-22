import { randomUUID } from "node:crypto";
import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { SignInScreen } from "../support/SignInScreen";

const ownName = (name: string) => `${name} ${randomUUID().slice(0, 8)}`;

const choice = (page: Page, label: string) => ({
	field: page.getByRole("combobox", { name: label }),
	options: page.getByRole("listbox").getByRole("option"),
	status: page.getByRole("status"),
	chosen: page.getByRole("button", { name: /^Remove/ }),
});

async function open(page: Page) {
	await page.goto("/orders/new");
	await new SignInScreen(page).signIn(await addPerson("sales"));
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("New order");
	// Until the page works, the button that shows the choices has the same role.
	await expect(page.getByRole("combobox", { name: "Customer" })).toHaveCount(1);
}

test("finds active customers by a name or a tax number and keeps the chosen one", async ({
	page,
}) => {
	const name = ownName("Biuro");
	const { taxNumber } = await addCustomer({ name: `A ${name}` });
	await addCustomer({ name: `B ${name}`, kind: "person" });
	await addCustomer({ name: `C ${name}`, kind: "person", inactive: true });
	const { field, options, status, chosen } = choice(page, "Customer");
	await open(page);

	await field.fill(name.toUpperCase());
	await expect(options).toHaveCount(2);
	await expect(options.first()).toContainText(`DE ${taxNumber?.number}`);
	await options.nth(1).click();
	await expect(options).toHaveCount(0);
	await expect(chosen).toHaveAccessibleName(`Remove B ${name}`);

	// A text that chooses nothing goes away, and the choice stays.
	await field.fill(randomUUID());
	await expect(status).toHaveText("Nothing found.");
	await page.locator("h1").click();
	await expect(chosen).toHaveAccessibleName(`Remove B ${name}`);

	await field.fill(taxNumber?.number ?? "");
	await expect(options).toHaveCount(1);
	await options.click();
	await expect(chosen).toHaveAccessibleName(`Remove A ${name}`);
});

test("a customer is chosen without a mouse", async ({ page }) => {
	const name = ownName("Biuro");
	await addCustomer({ name: `A ${name}` });
	await addCustomer({ name: `B ${name}` });
	const { keyboard } = page;
	const { field, options, chosen } = choice(page, "Customer");
	await open(page);

	await field.focus();
	await keyboard.type(name);
	await expect(options).toHaveCount(2);
	await expect(options.first()).toHaveAttribute("data-highlighted");
	await keyboard.press("ArrowDown");
	await keyboard.press("Enter");
	await expect(chosen).toHaveAccessibleName(`Remove B ${name}`);
	await expect(field).toBeFocused();
	await expect(options).toHaveCount(0);

	// Tab leaves the list behind.
	await keyboard.press("ArrowDown");
	await expect(options.first()).toBeVisible();
	await keyboard.press("Tab");
	await expect(options).toHaveCount(0);
	await expect(chosen).toHaveAccessibleName(`Remove B ${name}`);
	await field.focus();

	// Escape only closes the list.
	await keyboard.press("ArrowDown");
	await expect(options.first()).toBeVisible();
	await keyboard.press("Escape");
	await expect(options).toHaveCount(0);
	await expect(chosen).toHaveAccessibleName(`Remove B ${name}`);
});

test("a chosen customer is removed at once and not letter by letter", async ({ page }) => {
	const name = ownName("Biuro");
	await addCustomer({ name });
	const { field, options, chosen } = choice(page, "Customer");
	await open(page);
	const choose = async () => {
		await field.fill(name);
		await expect(options).toHaveCount(1);
		await field.press("Enter");
		await expect(chosen).toHaveAccessibleName(`Remove ${name}`);
		await expect(field).toHaveValue("");
		await expect(field).toHaveAccessibleDescription(name);
	};

	await choose();
	await chosen.click();
	await expect(chosen).toHaveCount(0);
	await expect(field).toBeFocused();
	await expect(field).toHaveAccessibleDescription("");

	await choose();
	await field.press("Backspace");
	await expect(chosen).toHaveCount(0);
	await expect(field).toBeFocused();

	// Backspace held down to delete a text stops before the choice.
	await choose();
	await field.pressSequentially("ab");
	for (let i = 0; i < 4; i++) {
		await page.keyboard.down("Backspace");
	}
	await page.keyboard.up("Backspace");
	await expect(field).toHaveValue("");
	// The open list hides the rest of the page from a screen reader.
	await field.press("Escape");
	await expect(options).toHaveCount(0);
	await expect(chosen).toHaveCount(1);
});

test("Enter pressed too early chooses nothing from the earlier results", async ({ page }) => {
	const name = ownName("Biuro");
	await addCustomer({ name });
	const { field, options } = choice(page, "Customer");
	await open(page);
	await field.fill(name);
	await expect(options).toHaveCount(1);

	await field.press("x");
	await field.press("Enter");
	await expect(page.getByRole("status")).toHaveText("Nothing found.");
	await expect(field).toHaveValue(`${name}x`);
});

test("shows the price and the stock of active products and is empty for the next one", async ({
	page,
}) => {
	const name = ownName("Lampa");
	const category = await addCategory({ name });
	const lamp = await addProduct({ name, category, stock: 1200 });
	await addProduct({ name: `${name} old`, category, inactive: true });
	const { field, options } = choice(page, "Add product");
	await open(page);

	await field.fill(lamp.sku);
	await expect(options).toHaveCount(1);
	await expect(options).toContainText(`${lamp.sku}129.99 PLN1,200 in stock`);
	await field.press("Enter");
	await expect(page.getByRole("list", { name: "Products" })).toContainText(name);
	await expect(field).toHaveValue("");

	await field.fill(name);
	await expect(options).toHaveCount(1);
});

test("says that there are more and when looking failed", async ({ page }) => {
	const name = ownName("Jan");
	await Promise.all(
		Array.from({ length: 21 }, (_, i) => addCustomer({ name: `${name} ${i}`, kind: "person" })),
	);
	const { field, options, status } = choice(page, "Customer");
	await open(page);

	await field.fill(name);
	await expect(options).toHaveCount(20);
	await expect(status).toContainText("Type more to find others.");

	await page.route("**/_serverFn/**", (route) => route.abort());
	await field.fill(`${name} 2`);
	await expect(status).toHaveText("Something went wrong. Try again in a moment.", {
		timeout: 15_000,
	});
	await expect(options).toHaveCount(0);
});
