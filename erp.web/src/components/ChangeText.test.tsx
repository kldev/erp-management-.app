import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { ChangeText } from "#/components/ChangeText";

test.each([
	[1, "+1"],
	[-30, "−30"],
	[-12500, "−12,500"],
])("%i is shown as %s", (change, shown) => {
	expect(render(<ChangeText change={change} />).replace(/<[^>]+>/g, "")).toBe(shown);
});
