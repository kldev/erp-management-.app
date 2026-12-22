import { addDays, dayInPoland, readDay } from "#/components/days";

const DAYS_TO_PAY = 14;

/** What a new invoice starts with. */
export function suggestedDueDate(now = new Date()): string {
	return addDays(dayInPoland(now), DAYS_TO_PAY);
}

/** Under the field of a due date. A passed one may be saved, so it is not an error yet. */
export function dueDateHint(typed: string) {
	const day = readDay(typed);
	return day !== undefined && day < dayInPoland()
		? "This day has passed. The invoice cannot be sent with it."
		: "The last day to pay";
}
