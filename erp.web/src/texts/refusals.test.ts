import { expect, test } from "vitest";
import { ApiError } from "#/api/ApiError";
import { errorText } from "#/texts/refusals";

test("explains a refusal by its code", () => {
	const error = new ApiError(409, { status: 409, code: "account.email_taken" });

	expect(errorText(error)).toBe("Another account already uses this e-mail.");
});

test.each([new ApiError(503, null), new Error("internal detail")])(
	"does not show details of a failure",
	(error) => {
		expect(errorText(error)).toBe("Something went wrong. Try again in a moment.");
	},
);
