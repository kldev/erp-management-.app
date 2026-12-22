import { z } from "zod";
import { refusalText } from "#/texts/refusals";

/** Reading what was typed in a form whose lines are counted by the API while the person types. */

export const requiredText = z.string().trim().min(1, refusalText("general.required"));

const MAX_QUANTITY = 1_000_000;

export const typedQuantity = requiredText
	.regex(/^-?\d+$/, { error: refusalText("general.invalid_format"), abort: true })
	.transform(Number)
	.pipe(
		z
			.number()
			.min(1, refusalText("general.out_of_range"))
			.max(MAX_QUANTITY, refusalText("general.out_of_range")),
	);

/** The first text of each field, by the names used in the API, e.g. lines[0].quantity. */
export function errorsByField(error: z.core.$ZodError): Record<string, string> {
	const errors: Record<string, string> = {};
	for (const { path, message } of error.issues) {
		errors[z.core.toDotPath(path)] ??= message;
	}
	return errors;
}
