import { MONTHS } from "#/components/DateTimeText";

/** A day without an hour, e.g. 23 Oct 2026. It has no time zone, so it is never counted into one. */
export function DateText({ value }: { value: string }) {
	const [year, month, day] = value.split("-").map(Number);
	return (
		<time dateTime={value} className="whitespace-nowrap">
			{`${day} ${MONTHS[(month ?? 0) - 1]} ${year}`}
		</time>
	);
}
