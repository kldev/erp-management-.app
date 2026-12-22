/** Days without an hour, written as in the API: 2026-10-23. So they have no time zone and compare as texts. */

const WARSAW = new Intl.DateTimeFormat("en-CA", {
	timeZone: "Europe/Warsaw",
	year: "numeric",
	month: "2-digit",
	day: "2-digit",
});

/** The day in Poland. */
export function dayInPoland(now = new Date()): string {
	const parts = Object.fromEntries(
		WARSAW.formatToParts(now).map(({ type, value }) => [type, value]),
	);
	return `${parts.year}-${parts.month}-${parts.day}`;
}

/** Written here, because browsers do not agree on them, e.g. "Sep" and "Sept". */
export const MONTHS = "Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec".split(" ");

export const MONTH_NAMES =
	"January February March April May June July August September October November December".split(
		" ",
	);

export function partsOf(day: string) {
	const [year = 0, month = 0, date = 0] = day.split("-").map(Number);
	return { year, month, date };
}

/** As people read it, e.g. 23 Oct 2026. */
export function dayText(day: string) {
	const { year, month, date } = partsOf(day);
	return `${date} ${MONTHS[month - 1]} ${year}`;
}

const utc = (day: string) => new Date(`${day}T00:00:00Z`);
const toDay = (date: Date) => date.toISOString().slice(0, 10);

export function addDays(day: string, days: number) {
	const date = utc(day);
	date.setUTCDate(date.getUTCDate() + days);
	return toDay(date);
}

/** The same date in another month, or its last day when it is shorter. */
export function addMonths(day: string, months: number) {
	const { year, month, date } = partsOf(day);
	const last = new Date(Date.UTC(year, month + months, 0)).getUTCDate();
	return toDay(new Date(Date.UTC(year, month - 1 + months, Math.min(date, last))));
}

/** The Monday of its week. */
export function weekStart(day: string) {
	return addDays(day, -((utc(day).getUTCDay() + 6) % 7));
}

/** Full weeks from Monday that cover the month of this day. */
export function weeksOfMonth(day: string) {
	const month = day.slice(0, 7);
	const weeks: string[][] = [];
	let monday = weekStart(`${month}-01`);
	do {
		const first = monday;
		weeks.push(Array.from({ length: 7 }, (_, index) => addDays(first, index)));
		monday = addDays(monday, 7);
	} while (monday.startsWith(month));
	return weeks;
}

/**
 * The day a person means, or nothing. The day comes before the month, as in Poland: 23 Oct 2026, 23.10.2026, 23/10/26.
 * A date copied from elsewhere may also start with the year.
 */
export function readDay(typed: string): string | undefined {
	const text = typed.trim().toLowerCase();
	const [, isoYear, isoMonth, isoDate] = /^(\d{4})-(\d{1,2})-(\d{1,2})$/.exec(text) ?? [];
	const [, date = isoDate, month = isoMonth, year = isoYear] =
		/^(\d{1,2})[\s./-]+(\d{1,2}|[a-z]{3,})[\s./-]+(\d{4}|\d{2})$/.exec(text) ?? [];
	if (!date || !month || !year) {
		return undefined;
	}
	const number = /^\d/.test(month)
		? Number(month)
		: MONTH_NAMES.findIndex((name) => name.toLowerCase().startsWith(month)) + 1;
	const pad = (part: string | number) => String(part).padStart(2, "0");
	const day = `${year.length === 2 ? `20${year}` : year}-${pad(number)}-${pad(date)}`;
	const read = utc(day);
	// The 31st of a shorter month would silently move to the next one.
	return !Number.isNaN(read.getTime()) && toDay(read) === day ? day : undefined;
}
