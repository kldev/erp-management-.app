import { ApiError } from "#/api/ApiError";
import type { RefusalCode } from "#/api/generated/models";
import { refusalText } from "#/texts/refusals";

/** Somebody saved a newer version in the meantime. */
export function isStale(error: unknown) {
	return error instanceof ApiError && error.code === "general.stale_version";
}

type Options<Field> = {
	/** Refusals of the whole request that are about one field, e.g. a taken e-mail. */
	places?: Partial<Record<RefusalCode, Field>>;
	/** Texts that fit this form better than the usual ones. */
	texts?: Partial<Record<RefusalCode, string>>;
};

/**
 * Splits a refusal into texts for the fields of a form and the rest, which belongs above the form.
 * An error of a field that the form does not have must not disappear.
 */
export function placeErrors<Field extends string>(
	error: unknown,
	fields: readonly Field[],
	options: Options<Field> = {},
) {
	const texts: Partial<Record<Field, string>> = {};
	const errors = error instanceof ApiError ? [...error.fieldErrors] : [];
	const place = error instanceof ApiError && error.code && options.places?.[error.code];
	if (place && error.code) {
		errors.push({ field: place, code: error.code });
	}
	const placed = errors.filter(({ field, code, limit }) => {
		const known = fields.find((name) => name === field);
		if (known) {
			texts[known] ??= options.texts?.[code] ?? refusalText(code, limit);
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
