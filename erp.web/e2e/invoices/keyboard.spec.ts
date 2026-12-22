import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCustomer } from "../support/customers";
import { tabTo } from "../support/keyboard";
import { addOrder } from "../support/orders";
import { SignInScreen } from "../support/SignInScreen";

test("makes invoices and takes them through every move without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const field = (name: string) => page.getByRole("textbox", { name });
	const heading = page.locator("h1");
	const status = page.getByRole("region", { name: "Status" }).getByRole("status").last();
	const customer = await addCustomer({ name: `Biuro ${randomUUID()}` });
	const order = await addOrder({ customer });

	/** The safe button has the focus, so the move needs one more Tab. */
	const confirm = async (move: string) => {
		await tabTo(page, button(move));
		await keyboard.press("Enter");
		const question = page.getByRole("alertdialog");
		await expect(question.getByRole("button").first()).toBeFocused();
		await keyboard.press("Tab");
		await expect(question.getByRole("button", { name: move })).toBeFocused();
		await keyboard.press("Enter");
	};
	const move = async (move: string, result: string) => {
		await confirm(move);
		await expect(status).toHaveText(result);
		await expect(status).toBeFocused();
	};
	const openList = async () => {
		const menu = page.getByRole("navigation", { name: "Main" });
		await tabTo(page, menu.getByRole("link", { name: "Invoices" }));
		await keyboard.press("Enter");
		await expect(heading).toHaveText("Invoices");
	};
	const create = async (currency: "PLN" | "EUR") => {
		await tabTo(page, page.getByRole("link", { name: "New invoice" }));
		await keyboard.press("Enter");
		await expect(heading).toHaveText("New invoice");
		await tabTo(page, page.getByRole("combobox", { name: "Customer" }));
		await keyboard.type(customer.name);
		await expect(page.getByRole("listbox").getByRole("option")).toHaveCount(1);
		await keyboard.press("Enter");
		await tabTo(page, page.getByRole("combobox", { name: "Currency" }));
		await keyboard.type(currency);
		await tabTo(page, field("Name of line 1"));
		await keyboard.type("Dojazd");
		await tabTo(page, field("Net unit price of line 1"));
		await keyboard.type("50");
		await tabTo(page, button("Create draft"));
		await keyboard.press("Enter");
		await expect(heading).toHaveText("Draft invoice");
	};

	await page.goto(`/orders/${order.id}`);
	await new SignInScreen(page).signIn(await addPerson("finance"));
	await tabTo(page, button("Create invoice"));
	await keyboard.press("Enter");
	await expect(field("Due date")).toBeFocused();
	await keyboard.press("Enter");
	await expect(heading).toHaveText("Draft invoice");

	await tabTo(page, button("Change due date"));
	await keyboard.press("Enter");
	await expect(field("Due date")).toBeFocused();
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("16/1/2099");
	await keyboard.press("Enter");
	await expect(page.getByText("The due date has been changed.")).toBeVisible();
	await expect(button("Change due date")).toBeFocused();
	await move("Send invoice", "Sent");
	await move("Mark as paid", "Paid");

	await openList();
	await create("EUR");
	await tabTo(page, page.getByRole("link", { name: "Edit" }));
	await keyboard.press("Enter");
	await tabTo(page, field("Quantity of line 1"));
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("3");
	await tabTo(page, button("Save"));
	await keyboard.press("Enter");
	await expect(heading).toHaveText("Draft invoice");
	await expect(page.getByRole("table", { name: "VAT summary" })).toContainText("184.50 EUR");
	await move("Send invoice", "Sent");
	await expect(page.getByRole("table", { name: "VAT summary" })).toContainText("VAT in PLN");
	await move("Cancel invoice", "Cancelled");

	await openList();
	await create("PLN");
	await confirm("Delete draft");
	await expect(heading).toHaveText("Invoices");
	await expect(page.locator(":focus")).toHaveText(
		`The draft for ${customer.name} has been deleted.`,
	);
});
