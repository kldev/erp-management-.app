/** Always the time of the company, so the server and every browser show the same. */
const WARSAW = new Intl.DateTimeFormat("en-GB", {
	timeZone: "Europe/Warsaw",
	year: "numeric",
	month: "numeric",
	day: "numeric",
	hour: "2-digit",
	minute: "2-digit",
	hourCycle: "h23",
});

/** Written here, because browsers do not agree on them, e.g. "Sep" and "Sept". */
export const MONTHS = "Jan Feb Mar Apr May Jun Jul Aug Sep Oct Nov Dec".split(" ");

/** A moment as people read it, e.g. 21 Dec 2026, 15:04. */
export function DateTimeText({ value }: { value: string }) {
	const { day, month, year, hour, minute } = Object.fromEntries(
		WARSAW.formatToParts(new Date(value)).map((part) => [part.type, part.value]),
	);
	return (
		<time dateTime={value} className="whitespace-nowrap">
			{`${Number(day)} ${MONTHS[Number(month) - 1]} ${year}, ${hour}:${minute}`}
		</time>
	);
}
