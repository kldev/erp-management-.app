import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import type { CountryCode } from "#/api/generated/models";
import { TaxNumberText } from "#/components/TaxNumberText";

test.each<[CountryCode, string]>([
	["PL", "PL 123456789"],
	["GR", "EL 123456789"],
])("a number from %s has its prefix", (country, text) => {
	expect(render(<TaxNumberText value={{ country, number: "123456789" }} />)).toContain(text);
});

test("a missing number is a dash", () => {
	expect(render(<TaxNumberText value={null} />)).toContain("–");
});
