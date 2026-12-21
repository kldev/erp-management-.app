import { renderToStaticMarkup as render } from "react-dom/server";
import { expect, test } from "vitest";
import { DateTimeText } from "#/components/DateTimeText";

test.each([
	["2026-12-21T14:04:59.123456Z", "21 Dec 2026, 15:04"],
	// Summer time, and already the next day in Warsaw.
	["2026-06-30T22:00:00Z", "1 Jul 2026, 00:00"],
	["2026-12-31T23:30:00Z", "1 Jan 2027, 00:30"],
	// The hour that comes twice.
	["2026-10-25T00:30:00Z", "25 Oct 2026, 02:30"],
	["2026-10-25T01:30:00Z", "25 Oct 2026, 02:30"],
	["2026-09-01T08:05:00Z", "1 Sep 2026, 10:05"],
])("%s is shown as %s", (value, shown) => {
	expect(render(<DateTimeText value={value} />).replace(/<[^>]+>/g, "")).toBe(shown);
});
