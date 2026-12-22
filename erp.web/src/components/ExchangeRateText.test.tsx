import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { ExchangeRateText } from "#/components/ExchangeRateText";

test("shows the rate as it came, with its table and day", () => {
	const value = { rate: "4.3000", table: "246/A/NBP/2026", date: "2026-12-18" };
	const html = render(<ExchangeRateText value={value} />);

	expect(html.replace(/<[^>]*>/g, "")).toBe(
		"1 EUR = 4.3000 PLN, NBP table 246/A/NBP/2026 of 18 Dec 2026",
	);
});
