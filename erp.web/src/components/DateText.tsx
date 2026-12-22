import { dayText } from "#/components/days";

/** A day without an hour, e.g. 23 Oct 2026. It has no time zone, so it is never counted into one. */
export function DateText({ value }: { value: string }) {
	return (
		<time dateTime={value} className="whitespace-nowrap">
			{dayText(value)}
		</time>
	);
}
