import { renderToStaticMarkup as render } from "react-dom/server";
import { afterEach, expect, test, vi } from "vitest";
import { DateText } from "#/components/DateText";

afterEach(() => vi.unstubAllEnvs());

test.each(["Pacific/Auckland", "America/Los_Angeles"])("shows the same day in %s", (zone) => {
	vi.stubEnv("TZ", zone);
	const text = (value: string) => render(<DateText value={value} />).replace(/<[^>]+>/g, "");

	expect(text("2026-10-23")).toBe("23 Oct 2026");
	expect(text("2027-01-01")).toBe("1 Jan 2027");
	expect(text("2026-12-31")).toBe("31 Dec 2026");
});
