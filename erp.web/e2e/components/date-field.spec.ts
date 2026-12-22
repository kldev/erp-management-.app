import { expect, type Page, test } from "@playwright/test";
import { addPerson } from "../support/accounts";
import { addCustomer } from "../support/customers";
import { addInvoice, dayFromToday, dayText } from "../support/invoices";
import { SignInScreen } from "../support/SignInScreen";

const field = (page: Page) => page.getByRole("textbox", { name: "Due date" });
const trigger = (page: Page) => page.getByRole("button", { name: "Open calendar: Due date" });
const calendar = (page: Page) => page.getByRole("grid");
const day = (page: Page, name: string) => calendar(page).getByRole("button", { name, exact: true });

/** The window with the due date of a draft, 16 January 2097. */
async function openWindow(page: Page) {
	const customer = await addCustomer({ name: "Biuro" });
	const { id } = await addInvoice({ customer, dueDate: "2097-01-16" });
	await page.goto(`/invoices/${id}`);
	await new SignInScreen(page).signIn(await addPerson("finance"));
	await page.getByRole("button", { name: "Change due date" }).click();
	await expect(field(page)).toHaveValue("16 Jan 2097");
}

test("a day is chosen with the mouse", async ({ page }) => {
	await openWindow(page);
	await trigger(page).click();
	await expect(day(page, "16 January 2097")).toBeFocused();
	await expect(day(page, "16 January 2097")).toHaveAttribute("aria-pressed", "true");

	await page.getByRole("button", { name: "Next month" }).click();
	await expect(calendar(page)).toHaveAccessibleName("February 2097");
	await page.getByRole("button", { name: "Previous month" }).click();
	await day(page, "20 January 2097").click();
	await expect(calendar(page)).toHaveCount(0);
	await expect(field(page)).toHaveValue("20 Jan 2097");

	await trigger(page).click();
	await page.getByRole("button", { name: "Today" }).click();
	await expect(field(page)).toHaveValue(dayText(dayFromToday(0)));

	// A chosen day is also something to lose.
	await page.getByRole("button", { name: "Close" }).click();
	await expect(page.getByRole("alertdialog")).toContainText("Discard the new due date?");
});

test("a day is chosen with the keyboard", async ({ page }) => {
	await openWindow(page);
	await field(page).press("ArrowDown");
	await expect(day(page, "16 January 2097")).toBeFocused();
	for (const [key, name] of [
		["ArrowRight", "17 January 2097"],
		["ArrowDown", "24 January 2097"],
		["Home", "21 January 2097"],
		["End", "27 January 2097"],
		["ArrowDown", "3 February 2097"],
		["PageUp", "3 January 2097"],
		["ArrowUp", "27 December 2096"],
		["ArrowLeft", "26 December 2096"],
		["Shift+PageDown", "26 December 2097"],
		["PageDown", "26 January 2098"],
		["Shift+PageDown", "26 January 2099"],
		["Shift+PageDown", "31 December 2099"],
		["ArrowRight", "31 December 2099"],
	] as const) {
		await page.keyboard.press(key);
		await expect(day(page, name), key).toBeFocused();
	}
	// Escape closes only the calendar and changes nothing.
	await page.keyboard.press("Escape");
	await expect(calendar(page)).toHaveCount(0);
	await expect(field(page)).toHaveValue("16 Jan 2097");

	await field(page).press("ArrowDown");
	await expect(day(page, "16 January 2097")).toBeFocused();
	await page.keyboard.press("ArrowLeft");
	await expect(day(page, "15 January 2097")).toBeFocused();
	await page.keyboard.press("Enter");
	await expect(field(page)).toHaveValue("15 Jan 2097");
	await field(page).press("Enter");
	await expect(page.getByRole("dialog")).toHaveCount(0);
	await expect(page.getByText("The due date has been changed.")).toBeVisible();
});

test("a typed day is shown the way it was understood", async ({ page }) => {
	await openWindow(page);
	await field(page).fill("3.2.2098");
	await field(page).blur();
	await expect(field(page)).toHaveValue("3 Feb 2098");
	await field(page).fill("30 Feb 2098");
	await field(page).blur();
	await expect(field(page)).toHaveValue("30 Feb 2098");
	// The calendar still opens, on today.
	await trigger(page).click();
	await expect(calendar(page).locator('[aria-current="date"]')).toBeFocused();
});
