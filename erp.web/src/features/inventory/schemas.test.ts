import { expect, test } from "vitest";
import { adjustmentFormSchema, readChange } from "#/features/inventory/schemas";
import { refusalText } from "#/texts/refusals";

test.each([
	["5", 5],
	[" -2 ", -2],
	["−2", -2],
	["+100", 100],
	["0", 0],
])("the change typed as %o is %i", (typed, change) => {
	expect(readChange(typed)).toBe(change);
	expect(adjustmentFormSchema.parse({ change: typed, reason: " Broken " })).toEqual({
		change,
		reason: "Broken",
	});
});

test.each([
	["", "general.required"],
	["  ", "general.required"],
	["2.5", "general.invalid_format"],
	["1,000", "general.invalid_format"],
	["-", "general.invalid_format"],
	["1e3", "general.invalid_format"],
	["99999999999", "general.out_of_range"],
] as const)("refuses the change %o with one error", (change, code) => {
	const { error } = adjustmentFormSchema.safeParse({ change, reason: "Broken" });
	expect(error?.issues.map(({ message }) => message)).toEqual([refusalText(code)]);
});

test("a reason is needed", () => {
	const { error } = adjustmentFormSchema.safeParse({ change: "1", reason: " " });
	expect(error?.issues[0]?.message).toBe(refusalText("stock.reason_required"));
});
