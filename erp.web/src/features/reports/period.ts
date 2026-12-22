import { z } from "zod";
import { addDays, addMonths, dayInPoland, readDay } from "#/components/days";

/** Days of a report with both ends, as in the API. */
export type Period = { from: string; to: string };

const day = z
	.string()
	.regex(/^\d{4}-\d\d-\d\d$/)
	.refine((text) => readDay(text) !== undefined);

/** The period in the address. A wrong day is left out instead of breaking the page. */
export const periodSearchSchema = z.object({
	from: day.optional().catch(undefined),
	to: day.optional().catch(undefined),
});

export const periodSchema = z.object({ from: day, to: day }) satisfies z.ZodType<Period>;

/** Half of a period says nothing, so then it is the current month too. */
export function periodOf({ from, to }: Partial<Period>, today = dayInPoland()): Period {
	return from && to ? { from, to } : monthOf(today);
}

/** Periods to choose with one click. */
export function commonPeriods(today = dayInPoland()): { name: string; period: Period }[] {
	const month = monthOf(today);
	return [
		{ name: "This month", period: month },
		{ name: "Previous month", period: monthOf(addMonths(today, -1)) },
		// Without the months that have not come yet.
		{ name: "This year", period: { from: `${today.slice(0, 4)}-01-01`, to: month.to } },
	];
}

function monthOf(today: string): Period {
	const from = `${today.slice(0, 7)}-01`;
	return { from, to: addDays(addMonths(from, 1), -1) };
}
