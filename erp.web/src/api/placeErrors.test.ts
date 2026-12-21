import { expect, test } from "vitest";
import { ApiError } from "#/api/ApiError";
import type { ProblemErrorsItem } from "#/api/generated/models";
import { placeErrors } from "#/api/placeErrors";

const refusal = (...errors: ProblemErrorsItem[]) =>
	new ApiError(400, { status: 400, code: "general.invalid_data", errors });

test("puts a text at each field and nothing above the form", () => {
	const error = refusal(
		{ field: "name", code: "general.required" },
		{ field: "email", code: "general.too_long" },
	);

	expect(placeErrors(error, ["email", "name"])).toEqual({
		texts: { name: "This field is required.", email: "This text is too long." },
		first: "email",
		rest: null,
	});
});

test("an error of an unknown field stays above the form", () => {
	const error = refusal(
		{ field: "email", code: "general.required" },
		{ field: "roles[0]", code: "account.unknown_role" },
	);

	expect(placeErrors(error, ["email"])).toMatchObject({ first: "email", rest: error });
});

test.each([new ApiError(503, null), new Error("internal")])("a failure has no fields", (error) => {
	expect(placeErrors(error, ["email"])).toEqual({ texts: {}, first: undefined, rest: error });
});

test("without an error there is nothing to show", () => {
	expect(placeErrors(null, ["email"]).rest).toBeNull();
});
