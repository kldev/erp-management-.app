import { expect, test } from "vitest";
import {
	addDays,
	addMonths,
	dayInPoland,
	dayText,
	readDay,
	weekStart,
	weeksOfMonth,
} from "#/components/days";

test("a new day begins at midnight in Poland", () => {
	expect(dayInPoland(new Date("2026-12-31T22:59:59Z"))).toBe("2026-12-31");
	expect(dayInPoland(new Date("2026-12-31T23:00:00Z"))).toBe("2027-01-01");
	expect(dayInPoland(new Date("2026-07-01T22:00:00Z"))).toBe("2026-07-02");
});

test.each([
	"5 Jan 2027",
	"05 january 2027",
	"5.1.2027",
	"05/01/2027",
	"5-1-27",
	" 5 1 2027 ",
	"2027-01-05",
])("reads %j as the fifth of January", (typed) => {
	expect(readDay(typed)).toBe("2027-01-05");
});

test.each([
	"",
	"5",
	"5 Jan",
	"31.02.2027",
	"29 Feb 2027",
	"13/13/2027",
	"5.0.2027",
	"0.1.2027",
	"5 Foo 2027",
	"5.1.202",
	"5.1.20270",
	"tomorrow",
])("does not guess what %j means", (typed) => {
	expect(readDay(typed)).toBeUndefined();
});

test("reads back what it writes", () => {
	expect(dayText("2028-02-29")).toBe("29 Feb 2028");
	for (let day = "2027-12-01"; day < "2029-01-01"; day = addDays(day, 1)) {
		expect(readDay(dayText(day))).toBe(day);
	}
});

test("moves by days and months", () => {
	expect(addDays("2026-12-31", 1)).toBe("2027-01-01");
	expect(addDays("2027-03-28", 1)).toBe("2027-03-29");
	expect(addMonths("2027-01-31", 1)).toBe("2027-02-28");
	expect(addMonths("2027-01-31", -2)).toBe("2026-11-30");
	expect(addMonths("2027-12-05", 1)).toBe("2028-01-05");
	expect(addMonths("2028-02-29", 12)).toBe("2029-02-28");
	expect(weekStart("2027-01-03")).toBe("2026-12-28");
	expect(weekStart("2027-01-04")).toBe("2027-01-04");
});

test("a month is shown in full weeks from Monday", () => {
	const january = weeksOfMonth("2027-01-15");
	expect(january).toHaveLength(5);
	expect(january[0]?.[0]).toBe("2026-12-28");
	expect(january[4]?.[6]).toBe("2027-01-31");
	// February 2027 starts on Monday and ends on Sunday.
	expect(weeksOfMonth("2027-02-10")).toHaveLength(4);
	expect(weeksOfMonth("2027-05-10")).toHaveLength(6);
});
