import { addDays, dayInPoland } from "#/components/days";

const DAYS_TO_PAY = 14;

/** What a new invoice starts with. */
export function suggestedDueDate(now = new Date()): string {
	return addDays(dayInPoland(now), DAYS_TO_PAY);
}
