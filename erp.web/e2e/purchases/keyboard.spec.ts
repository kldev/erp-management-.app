import { randomUUID } from "node:crypto";
import { expect, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCategory, addProduct } from "../support/catalog";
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

test("takes a purchase through every move without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const button = (name: string) => page.getByRole("button", { name });
	const status = page.getByRole("region", { name: "Status" }).getByRole("status");
	const question = page.getByRole("alertdialog");
	const supplier = await addSupplier({ name: `Hurt ${randomUUID()}` });
	/** The safe button has the focus, so the action needs one more Tab. */
	const act = async (action: string) => {
		await tabTo(page, button(action));
		await keyboard.press("Enter");
		await expect(question.getByRole("button").first()).toBeFocused();
		await keyboard.press("Tab");
		await expect(question.getByRole("button", { name: action })).toBeFocused();
		await keyboard.press("Enter");
	};
	const move = async (action: string, result: string) => {
		await act(action);
		await expect(status).toHaveText(result);
		await expect(status).toBeFocused();
	};

	const { id } = await addPurchase({ supplier });
	await page.goto(`/purchases/${id}`);
	await new SignInScreen(page).signIn(await addPerson("purchasing", "warehouse"));
	await move("Submit", "Submitted");
	await move("Approve", "Approved");
	await move("Receive goods", "Received");

	const other = await addPurchase({ supplier, status: "submitted" });
	await page.goto(`/purchases/${other.id}`);
	await move("Cancel purchase", "Cancelled");

	const draft = await addPurchase({ supplier });
	await page.goto(`/purchases/${draft.id}`);
	await act("Delete draft");
	await expect(page).toHaveURL("/purchases");
	await expect(page.locator(":focus")).toHaveText(`The draft ${draft.number} has been deleted.`);
});

test("makes and changes a purchase without a mouse", async ({ page }) => {
	const { keyboard } = page;
	const heading = page.locator("h1");
	const name = `Lampa ${randomUUID()}`;
	const lamp = await addProduct({ name, category: await addCategory({ name }) });
	const supplier = await addSupplier({ name: `Hurt ${randomUUID()}` });
	const quantity = page.getByRole("textbox", { name: "Quantity" });
	const price = page.getByRole("textbox", { name: "Net unit price" });
	await page.goto("/purchases");
	await new SignInScreen(page).signIn(await addPerson("purchasing"));
	await tabTo(page, page.getByRole("link", { name: "New purchase" }));
	await keyboard.press("Enter");
	await expect(heading).toHaveText("New purchase");
	await tabTo(page, page.getByRole("combobox", { name: "Supplier" }));
	await keyboard.type(supplier.name);
	await expect(page.getByRole("listbox").getByRole("option")).toHaveCount(1);
	await keyboard.press("Enter");
	await tabTo(page, page.getByRole("combobox", { name: "Add product" }));
	await keyboard.type(lamp.sku);
	await expect(page.getByRole("listbox").getByRole("option")).toHaveCount(1);
	await keyboard.press("Enter");
	await expect(quantity).toBeFocused();
	await keyboard.type("100");
	await keyboard.press("Tab");
	await expect(price).toBeFocused();
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("79,5");
	await expect(page.getByText("Net total7,950.00 PLN")).toBeVisible();
	await tabTo(page, page.getByRole("button", { name: "Create draft" }));
	await keyboard.press("Enter");
	await expect(heading).toHaveText(/^PO-/);

	await tabTo(page, page.getByRole("link", { name: "Edit" }));
	await keyboard.press("Enter");
	await expect(heading).toHaveText(/^Edit PO-/);
	await tabTo(page, page.getByRole("combobox", { name: "Currency" }));
	await keyboard.type("EUR");
	await tabTo(page, quantity);
	await keyboard.press("ControlOrMeta+a");
	await keyboard.type("10");
	await tabTo(page, page.getByRole("button", { name: "Save" }));
	await keyboard.press("Enter");
	await expect(heading).toHaveText(/^PO-/);
	await expect(page.getByText("Net total795.00 EUR")).toBeVisible();
});
