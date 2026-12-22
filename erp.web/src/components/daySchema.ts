import { z } from "zod";
import { readDay } from "#/components/days";
import { refusalText } from "#/texts/refusals";

/** A day as typed on the left, as the API takes it on the right. */
export const daySchema = z
	.string()
	.trim()
	.min(1, { error: refusalText("general.required"), abort: true })
	.transform((typed, context) => {
		const day = readDay(typed);
		if (!day) {
			context.addIssue({ code: "custom", message: "Enter a full date, e.g. 23 Oct 2026." });
			return z.NEVER;
		}
		return day;
	});
