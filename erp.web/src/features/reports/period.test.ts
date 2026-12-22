import { describe, expect, it } from "vitest";
import { commonPeriods, periodOf, periodSearchSchema } from "#/features/reports/period";

describe("the period of a report", () => {
	it("is the current month when the address has none, or only a half", () => {
		const month = { from: "2028-02-01", to: "2028-02-29" };
		expect(periodOf({}, "2028-02-10")).toEqual(month);
		expect(periodOf({ from: "2027-01-01" }, "2028-02-10")).toEqual(month);
		const chosen = { from: "2027-01-01", to: "2027-01-05" };
		expect(periodOf(chosen, "2028-02-10")).toEqual(chosen);
	});

	it("goes back over the new year", () => {
		expect(commonPeriods("2027-01-31")).toEqual([
			{ name: "This month", period: { from: "2027-01-01", to: "2027-01-31" } },
			{ name: "Previous month", period: { from: "2026-12-01", to: "2026-12-31" } },
			{ name: "This year", period: { from: "2027-01-01", to: "2027-01-31" } },
		]);
	});

	it.each(["2026-02-30", "yesterday", "1.12.2026", 2026, ""])("leaves out %s", (from) => {
		expect(periodSearchSchema.parse({ from, to: "2026-12-31" })).toEqual({ to: "2026-12-31" });
	});
});
