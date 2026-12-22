import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
import { addCustomer } from "../support/customers";
import { tabTo } from "../support/keyboard";
import { SignInScreen } from "../support/SignInScreen";

test("creates orders and takes them through every move without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const field = (name: string) => page.getByRole("combobox", { name });
	const heading = page.locator("h1");
	const status = page.getByRole("region", { name: "Status" }).getByRole("status");
	const name = `Lampa ${randomUUID()}`;
	const lamp = await addProduct({ name, category: await addCategory({ name }), stock: 10 });
	const customer = await addCustomer({ name: `Biuro ${randomUUID()}` });

	const deliverToBerlin = async () => {
		await expect(page.getByRole("radio", { name: "Another address in the EU" })).toBeChecked();
		for (const [name, value] of [
			["Street", "Hafenstraße 12"],
			["Postal code", "10115"],
			["City", "Berlin"],
		] as const) {
			await tabTo(page, page.getByRole("textbox", { name }));
			await keyboard.type(value);
		}
		await tabTo(page, field("Country"));
		await keyboard.type("Germany");
		await expect(field("Country")).toHaveValue("DE");
	};
	const order = async (currency: "PLN" | "EUR") => {
		await tabTo(page, page.getByRole("link", { name: "New order" }));
		await keyboard.press("Enter");
		await expect(heading).toHaveText("New order");
		await tabTo(page, field("Customer"));
		await keyboard.type(customer.name);
		await expect(page.getByRole("listbox").getByRole("option")).toHaveCount(1);
		await keyboard.press("Enter");
		await tabTo(page, page.getByRole("radio", { name: "Address of the customer" }));
		await keyboard.press("ArrowDown");
		if (currency === "PLN") {
			await keyboard.press("ArrowDown");
			await expect(page.getByRole("radio", { name: "Pickup from our warehouse" })).toBeChecked();
		} else {
			await deliverToBerlin();
		}
		await tabTo(page, field("Currency"));
		await keyboard.type(currency);
		await expect(field("Currency")).toHaveValue(currency);
		await tabTo(page, field("Add product"));
		await keyboard.type(lamp.sku);
		await expect(page.getByRole("listbox").getByRole("option")).toHaveCount(1);
		await keyboard.press("Enter");
		await expect(page.getByRole("textbox", { name: "Quantity" })).toBeFocused();
		await keyboard.type("2");
		const total = page.getByRole("status").filter({ hasText: "Net total" });
		await expect(total).toHaveText(
			currency === "PLN" ? "Net total259.98 PLN" : /^Net total\d+\.\d\d EUR$/,
		);
		await tabTo(page, button("Create order"));
		await keyboard.press("Enter");
		await expect(heading).toHaveText(/^SO-/);
	};
	/** The safe button has the focus, so the move needs one more Tab. */
	const move = async (move: string, result: string) => {
		await tabTo(page, button(move));
		await keyboard.press("Enter");
		const question = page.getByRole("alertdialog");
		await expect(question.getByRole("button").first()).toBeFocused();
		await keyboard.press("Tab");
		await expect(question.getByRole("button", { name: move })).toBeFocused();
		await keyboard.press("Enter");
		await expect(status).toHaveText(result);
		await expect(status).toBeFocused();
	};

	await page.goto("/orders");
	await new SignInScreen(page).signIn(await addPerson("sales"));
	await order("PLN");
	await move("Mark as shipped", "Shipped");
	await move("Mark as delivered", "Delivered");

	const menu = page.getByRole("navigation", { name: "Main" });
	await tabTo(page, menu.getByRole("link", { name: "Orders" }));
	await keyboard.press("Enter");
	await expect(heading).toHaveText("Orders");
	await order("EUR");
	await expect(page.getByText("Berlin")).toBeVisible();
	await move("Cancel order", "Cancelled");
});
