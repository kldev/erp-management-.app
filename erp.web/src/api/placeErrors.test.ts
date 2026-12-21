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

test("a refusal of the whole request can belong to a field, with a text of the form", () => {
	const taken = new ApiError(409, { status: 409, code: "account.email_taken" });
	const options = {
		places: { "account.email_taken": "email" },
		texts: { "account.weak_password": "Too short or too long." },
	} as const;

	expect(placeErrors(taken, ["name", "email"], options)).toEqual({
		texts: { email: "Another account already uses this e-mail." },
		first: "email",
		rest: null,
	});
	expect(placeErrors(taken, ["name", "email"]).rest).toBe(taken);
	const weak = refusal({ field: "temporaryPassword", code: "account.weak_password" });
	expect(placeErrors(weak, ["temporaryPassword"], options).texts).toEqual({
		temporaryPassword: "Too short or too long.",
	});
});
