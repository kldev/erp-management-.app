import { randomUUID } from "node:crypto";
import { expect, type Locator, type Page, test } from "@playwright/test";
import { addPerson } from "./accounts";
import { addCategory, addProduct } from "./catalog";
import { addCustomer, newTaxNumber } from "./customers";
import { addOrder } from "./orders";
import { SignInScreen } from "./SignInScreen";
import { ADMIN } from "./settings";

async function tabTo(page: Page, target: Locator) {
	await expect(async () => {
		await page.keyboard.press("Tab");
		await expect(target).toBeFocused({ timeout: 50 });
	}).toPass({ intervals: [0] });
}

test("signs in, opens a page and signs out without a mouse", async ({ page }) => {
	const ewa = await addPerson("sales");
	const { keyboard } = page;
	const screen = new SignInScreen(page);
	await page.goto("/");
	await expect(screen.email).toBeFocused();
	await keyboard.type(ewa.email);
	await keyboard.press("Tab");
	await keyboard.type(ewa.password);
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(ewa.name);

	const orders = page
		.getByRole("navigation", { name: "Main" })
		.getByRole("link", { name: "Orders" });
	await tabTo(page, orders);
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText("Orders");

	const account = page.getByRole("button", { name: "your account" });
	await tabTo(page, account);
	await keyboard.press("Enter");
	await expect(page.getByRole("menuitem", { name: "Change password" })).toBeFocused();
	await keyboard.press("Escape");
	await expect(page.getByRole("menu")).toHaveCount(0);
	await expect(account).toBeFocused();

	await keyboard.press("Enter");
	await expect(page.getByRole("menuitem", { name: "Change password" })).toBeFocused();
	await keyboard.press("ArrowDown");
	await keyboard.press("Enter");
	await expect(page).toHaveURL("/sign-in");
});

test("creates an account, changes it and blocks it without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const role = (name: string) => page.getByRole("checkbox", { name });
	const ewa = `Ewa ${randomUUID()}`;
	await page.goto("/accounts");
	await new SignInScreen(page).signIn(ADMIN);
	await expect(page.getByRole("table", { name: "Accounts" })).toBeVisible();

	await tabTo(page, button("New account"));
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog").getByLabel("Name")).toBeFocused();
	await keyboard.type(ewa);
	await keyboard.press("Tab");
	await keyboard.type(`${randomUUID()}@example.com`);
	await keyboard.press("Tab");
	await keyboard.type("temporary-of-ewa");
	await tabTo(page, role("Sales"));
	await keyboard.press("Space");
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(button("New account")).toBeFocused();

	await tabTo(page, page.getByRole("status").getByRole("link", { name: ewa }));
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(ewa);
	await tabTo(page, role("Finance"));
	await keyboard.press("Space");
	await tabTo(page, button("Save roles"));
	await keyboard.press("Enter");
	await expect(page.getByText("Saved", { exact: true })).toBeVisible();

	await tabTo(page, button("Block account"));
	await keyboard.press("Enter");
	await expect(button("Keep active")).toBeFocused();
	await keyboard.press("Tab");
	await keyboard.press("Enter");
	await expect(button("Unblock account")).toBeFocused();
	await expect(page.getByText("Blocked", { exact: true })).toHaveCount(2);
});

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

test("adds a customer and changes it without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const field = (name: string) => page.getByRole("dialog").getByLabel(name, { exact: true });
	const customer = `Büro ${randomUUID()}`;
	const { number } = newTaxNumber();
	await page.goto("/customers");
	await new SignInScreen(page).signIn(await addPerson("sales"));
	await tabTo(page, button("New customer"));
	await keyboard.press("Enter");
	await expect(field("Name")).toBeFocused();
	await keyboard.type(customer);
	await keyboard.press("Tab");
	await expect(field("Tax country")).toBeFocused();
	await keyboard.type("Germany");
	await expect(field("Tax country")).toHaveValue("DE");
	await keyboard.press("Tab");
	await keyboard.type(number);
	await keyboard.press("Tab");
	await keyboard.type("Hafenstraße 12");
	await keyboard.press("Tab");
	await keyboard.type("10115");
	await keyboard.press("Tab");
	await keyboard.type("Berlin");
	await keyboard.press("Tab");
	await keyboard.type("Germany");
	await expect(field("Country")).toHaveValue("DE");
	await keyboard.press("Tab");
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(button("New customer")).toBeFocused();

	await tabTo(page, page.getByRole("status").getByRole("link", { name: customer }));
	await keyboard.press("Enter");
	await expect(page.getByRole("heading", { level: 1 })).toHaveText(customer);
	await tabTo(page, button("Change address"));
	await keyboard.press("Enter");
	await expect(field("Street")).toBeFocused();
	await tabTo(page, field("City"));
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("Hamburg");
	await keyboard.press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(button("Change address")).toBeFocused();
	await expect(page.getByText(/Hamburg/)).toBeVisible();

	await tabTo(page, button("Change e-mail"));
	await keyboard.press("Enter");
	await expect(field("E-mail")).toBeFocused();
	await keyboard.type("einkauf@example.com");
	await keyboard.press("Enter");
	await expect(button("Change e-mail")).toBeFocused();
	await keyboard.press("Tab");
	await expect(button("Change phone")).toBeFocused();
	await keyboard.press("Enter");
	await expect(field("Phone")).toBeFocused();
	await keyboard.type("12 345");
	await keyboard.press("Enter");
	await expect(button("Change phone")).toBeFocused();
	await expect(page.getByText("einkauf@example.com")).toBeVisible();
	await expect(page.getByText("12 345")).toBeVisible();

	await tabTo(page, button("Change details"));
	await keyboard.press("Enter");
	await expect(field("Name")).toBeFocused();
	await keyboard.press("Shift+Tab");
	await expect(field("Kind")).toBeFocused();
	await keyboard.type("Person");
	await expect(field("Tax number")).toHaveCount(0);
	await tabTo(page, page.getByRole("dialog").getByRole("button", { name: "Save" }));
	await keyboard.press("Enter");
	await expect(button("Change details")).toBeFocused();
	await expect(page.getByText("Person", { exact: true })).toBeVisible();

	await tabTo(page, button("Deactivate customer"));
	await keyboard.press("Enter");
	await expect(button("Activate customer")).toBeFocused();
	await expect(button("Activate customer")).toBeEnabled();
	await expect(page.getByText("Inactive", { exact: true })).toHaveCount(2);
});

test("creates orders and takes them through every move without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const field = (name: string) => page.getByRole("combobox", { name });
	const heading = page.locator("h1");
	const status = page.getByRole("region", { name: "Status" }).getByRole("status");
	const name = `Lampa ${randomUUID()}`;
	const lamp = await addProduct({ name, category: await addCategory({ name }), stock: 10 });
	const customer = await addCustomer({ name: `Biuro ${randomUUID()}` });

	const order = async () => {
		await tabTo(page, page.getByRole("link", { name: "New order" }));
		await keyboard.press("Enter");
		await expect(heading).toHaveText("New order");
		await tabTo(page, field("Customer"));
		await keyboard.type(customer.name);
		await expect(page.getByRole("option")).toHaveCount(1);
		await keyboard.press("Enter");
		await tabTo(page, page.getByRole("radio", { name: "Address of the customer" }));
		await keyboard.press("ArrowDown");
		await keyboard.press("ArrowDown");
		await expect(page.getByRole("radio", { name: "Pickup from our warehouse" })).toBeChecked();
		await tabTo(page, field("Add product"));
		await keyboard.type(lamp.sku);
		await expect(page.getByRole("option")).toHaveCount(1);
		await keyboard.press("Enter");
		await expect(page.getByRole("textbox", { name: "Quantity" })).toBeFocused();
		await keyboard.type("2");
		await expect(page.getByText("Net total259.98 PLN")).toBeVisible();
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
	await order();
	await move("Mark as shipped", "Shipped");
	await move("Mark as delivered", "Delivered");

	const menu = page.getByRole("navigation", { name: "Main" });
	await tabTo(page, menu.getByRole("link", { name: "Orders" }));
	await keyboard.press("Enter");
	await expect(heading).toHaveText("Orders");
	await order();
	await move("Cancel order", "Cancelled");
});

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
	const create = async () => {
		await tabTo(page, page.getByRole("link", { name: "New invoice" }));
		await keyboard.press("Enter");
		await expect(heading).toHaveText("New invoice");
		await tabTo(page, page.getByRole("combobox", { name: "Customer" }));
		await keyboard.type(customer.name);
		await expect(page.getByRole("option")).toHaveCount(1);
		await keyboard.press("Enter");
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
	await create();
	await tabTo(page, page.getByRole("link", { name: "Edit" }));
	await keyboard.press("Enter");
	await tabTo(page, field("Quantity of line 1"));
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("3");
	await tabTo(page, button("Save"));
	await keyboard.press("Enter");
	await expect(heading).toHaveText("Draft invoice");
	await expect(page.getByRole("table", { name: "VAT summary" })).toContainText("184.50 PLN");
	await move("Send invoice", "Sent");
	await move("Cancel invoice", "Cancelled");

	await openList();
	await create();
	await confirm("Delete draft");
	await expect(heading).toHaveText("Invoices");
	await expect(page.locator(":focus")).toHaveText(
		`The draft for ${customer.name} has been deleted.`,
	);
});

test("the first Tab offers to skip the menu", async ({ page }) => {
	await page.goto("/nothing-here");
	await new SignInScreen(page).signIn(await addPerson("sales"));
	await expect(page.getByRole("heading", { name: "Page not found" })).toBeVisible();
	await page.reload();

	await page.keyboard.press("Tab");
	const skip = page.getByRole("link", { name: "Skip to content" });
	await expect(skip).toBeFocused();
	await expect(skip).toBeInViewport();
	await page.keyboard.press("Enter");
	await page.keyboard.press("Tab");
	await expect(page.getByRole("main").getByRole("link")).toBeFocused();
});

test.describe("on a phone", () => {
	test.use({ viewport: { width: 360, height: 740 } });

	test("Escape closes the menu and focus returns to its button", async ({ page }) => {
		await page.goto("/");
		await new SignInScreen(page).signIn(await addPerson("sales"));
		const button = page.getByRole("button", { name: "Open menu" });
		await button.focus();
		await page.keyboard.press("Enter");
		const menu = page.getByRole("dialog", { name: "Menu" });
		await expect(menu.locator(":focus")).toHaveCount(1);
		await page.keyboard.press("Escape");
		await expect(menu).toHaveCount(0);
		await expect(button).toBeFocused();
	});
});
