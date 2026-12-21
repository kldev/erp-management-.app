import { renderToStaticMarkup } from "react-dom/server";
import { expect, test } from "vitest";
import { PercentText } from "#/components/PercentText";

test.each([
	["10.00", "10%"],
	["100.00", "100%"],
	["12.50", "12.5%"],
	["0.05", "0.05%"],
	["0.00", "–"],
])("shows %s as %s", (value, text) => {
	expect(renderToStaticMarkup(<PercentText value={value} />)).toBe(`<span>${text}</span>`);
});
