import { expect, test } from "vitest";
import { returnAddress } from "#/features/auth/returnAddress";

test.each(["/", "/accounts", "/accounts?status=active&page=2#list"])("returns to %s", (address) => {
	expect(returnAddress(address)).toBe(address);
});

test.each([
	undefined,
	"",
	"https://evil.example",
	"//evil.example",
	"/\\evil.example",
	"\\\\evil.example",
	"/.//evil.example",
	"/%2e//evil.example",
	"/\t/evil.example",
	"javascript:alert(1)",
	"http://",
	"/sign-in?redirect=/sign-in",
])("does not return to %j", (address) => {
	expect(returnAddress(address)).toBe("/");
});
