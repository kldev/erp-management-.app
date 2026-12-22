const WARSAW = new Intl.DateTimeFormat("en-CA", {
	timeZone: "Europe/Warsaw",
	year: "numeric",
	month: "2-digit",
	day: "2-digit",
});

/** The day in Poland, written like the dates of the API, so both can be compared as texts. */
export function dayInPoland(now = new Date()): string {
	const parts = Object.fromEntries(
		WARSAW.formatToParts(now).map(({ type, value }) => [type, value]),
	);
	return `${parts.year}-${parts.month}-${parts.day}`;
}
