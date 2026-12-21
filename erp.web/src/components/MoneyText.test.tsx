import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { groupThousands, MoneyText } from "#/components/MoneyText";

test.each([
	["0.00", "0.00"],
	["129.99", "129.99"],
	["999.00", "999.00"],
	["1000.00", "1,000.00"],
	["13840.70", "13,840.70"],
	["9999999.99", "9,999,999.99"],
	["-1234.50", "-1,234.50"],
	["-123.00", "-123.00"],
	// As a number it would lose its last digits.
	["90071992547409931.01", "90,071,992,547,409,931.01"],
])("%s is shown as %s", (amount, shown) => {
	expect(groupThousands(amount)).toBe(shown);
});

test("the currency stands after the amount", () => {
	const html = render(<MoneyText value={{ amount: "13840.70", currency: "PLN" }} />);
	expect(html.replace(/<[^>]+>/g, "")).toBe("13,840.70 PLN");
});
