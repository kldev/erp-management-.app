import { ApiError } from "#/api/ApiError";
import { refusalText } from "#/texts/refusals";

/**
 * Splits a refusal into texts for the fields of a form and the rest, which belongs above the form.
 * An error of a field that the form does not have must not disappear.
 */
export function placeErrors<Field extends string>(error: unknown, fields: readonly Field[]) {
	const texts: Partial<Record<Field, string>> = {};
	const errors = error instanceof ApiError ? error.fieldErrors : [];
	const placed = errors.filter(({ field, code }) => {
		const known = fields.find((name) => name === field);
		if (known) {
			texts[known] ??= refusalText(code);
		}
		return known;
	});
	const complete = errors.length > 0 && placed.length === errors.length;
	return {
		texts,
		first: fields.find((name) => texts[name]),
		rest: complete ? null : error,
	};
}
