import { expect, test } from "vitest";
import { dayInPoland } from "#/features/invoices/dueDate";

test("a new day begins at midnight in Poland", () => {
	expect(dayInPoland(new Date("2026-12-31T22:59:59Z"))).toBe("2026-12-31");
	expect(dayInPoland(new Date("2026-12-31T23:00:00Z"))).toBe("2027-01-01");
	expect(dayInPoland(new Date("2026-07-01T22:00:00Z"))).toBe("2026-07-02");
});
