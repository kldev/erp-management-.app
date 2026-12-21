import { afterEach, expect, test, vi } from "vitest";
import { ApiError } from "#/api/ApiError";
import { apiErrorAdapter, hasServerFnHeader, serverFnFetch } from "#/api/boundary";
import type { Problem } from "#/api/generated/models";

afterEach(() => vi.unstubAllGlobals());

test("a refusal keeps its code and fields on the way to the browser", () => {
	const problem: Problem = {
		status: 400,
		code: "general.invalid_data",
		errors: [{ field: "email", code: "general.required" }],
	};
	const sent = JSON.stringify(apiErrorAdapter.toSerializable(new ApiError(400, problem)));

	const error = apiErrorAdapter.fromSerializable(JSON.parse(sent));

	expect(error).toBeInstanceOf(ApiError);
	expect(error).toMatchObject({ status: 400, code: "general.invalid_data" });
	expect(error.fieldErrors).toEqual(problem.errors);
});

test("requires the header of the client", () => {
	expect(hasServerFnHeader(new Request("http://localhost"))).toBe(false);
	const headers = { "x-tsr-serverFn": "true" };
	expect(hasServerFnHeader(new Request("http://localhost", { headers }))).toBe(true);
});

test("a front-end server that is down gives 503", async () => {
	vi.stubGlobal("fetch", () => Promise.reject(new TypeError("Failed to fetch")));

	await expect(serverFnFetch("/")).rejects.toMatchObject({ status: 503 });
});

test("an answer of a proxy keeps its status, an answer of a function passes untouched", async () => {
	vi.stubGlobal("fetch", async () => new Response("Bad gateway", { status: 502 }));
	await expect(serverFnFetch("/")).rejects.toMatchObject({ status: 502 });

	const answer = new Response("{}", { status: 500, headers: { "x-tss-serialized": "true" } });
	vi.stubGlobal("fetch", async () => answer);
	expect(await serverFnFetch("/")).toBe(answer);
});
