import { expect, test } from "vitest";
import { suggestedDueDate } from "#/features/invoices/dueDate";

test("suggests a due date in two weeks", () => {
	expect(suggestedDueDate(new Date("2026-12-22T10:00:00Z"))).toBe("2027-01-05");
	// The clocks change on 28 March, and it is already the 20th in Poland.
	expect(suggestedDueDate(new Date("2027-03-19T23:30:00Z"))).toBe("2027-04-03");
});
