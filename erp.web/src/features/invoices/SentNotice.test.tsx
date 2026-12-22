import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { SentNotice } from "#/features/invoices/SentNotice";

const pln = (amount: string) => ({ amount, currency: "PLN" as const });
const text = (expected: string) =>
	render(
		<SentNotice
			sent={{ number: "INV-2026-00001", version: 2, grossTotal: pln("124.50") }}
			expected={pln(expected)}
		/>,
	).replace(/<[^>]+>/g, "");

test("names both totals only when the VAT has changed", () => {
	expect(text("124.50")).toBe("Sent as INV-2026-00001");
	expect(text("123.00")).toContain("sent for 124.50 PLN instead of 123.00 PLN");
});
