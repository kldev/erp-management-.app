import { createServer, type IncomingMessage, type ServerResponse } from "node:http";
import type { AddressInfo } from "node:net";
import { afterEach, beforeEach, expect, test, vi } from "vitest";
import { ApiError } from "#/api/ApiError";
import { callApi } from "#/api/callApi";

// A small real server in place of the API, so real headers and cookies go through.
let answer: (request: IncomingMessage, response: ServerResponse) => void;
let received: IncomingMessage;
let apiUrl: string;
const server = createServer((request, response) => {
	received = request;
	answer(request, response);
});

beforeEach(async () => {
	await new Promise<void>((resolve) => server.listen(0, "127.0.0.1", resolve));
	apiUrl = `http://127.0.0.1:${(server.address() as AddressInfo).port}`;
	answer = (_, response) => response.writeHead(204).end();
	vi.spyOn(console, "error").mockImplementation(() => {});
});

afterEach(async () => {
	vi.restoreAllMocks();
	server.closeAllConnections();
	await new Promise((resolve) => server.close(resolve));
});

function call(headers: Record<string, string> = {}, more = {}) {
	const cookies: string[] = [];
	const result = callApi<unknown>(
		"/api/auth/me?search=ewa",
		{ method: "PUT", body: "{}", headers: { "Content-Type": "application/json" } },
		{
			apiUrl,
			header: (name) => headers[name],
			setCookie: (cookie) => cookies.push(cookie),
			...more,
		},
	);
	return { result, cookies };
}

async function errorOf(result: Promise<unknown>) {
	const error = await result.catch((reason) => reason);
	expect(error).toBeInstanceOf(ApiError);
	return error as ApiError;
}

test("passes on the origin and only the session cookie", async () => {
	await call({
		Origin: "http://localhost:3000",
		"Sec-Fetch-Site": "same-origin",
		Cookie: "theme=dark; erp.session=key; erp.session.other=x",
		"X-Forwarded-For": "10.0.0.1",
	}).result;

	expect(received.headers).toMatchObject({
		origin: "http://localhost:3000",
		"sec-fetch-site": "same-origin",
		cookie: "erp.session=key",
		"content-type": "application/json",
	});
	expect(received.headers).not.toHaveProperty("x-forwarded-for");
});

test("does not make up a missing origin or cookie", async () => {
	await call({ Cookie: "theme=dark" }).result;

	expect(received.headers).not.toHaveProperty("origin");
	expect(received.headers).not.toHaveProperty("sec-fetch-site");
	expect(received.headers).not.toHaveProperty("cookie");
});

test("passes back only the session cookie, unchanged", async () => {
	const cookie = "erp.session=key; Path=/; Secure; HttpOnly; SameSite=Lax";
	answer = (_, response) =>
		response.writeHead(204, { "Set-Cookie": [cookie, "other=1; Path=/"] }).end();

	const { result, cookies } = call();

	expect(await result).toBeUndefined();
	expect(cookies).toEqual([cookie]);
});

test("returns the body", async () => {
	answer = (_, response) =>
		response.writeHead(200, { "Content-Type": "application/json" }).end('{"version":2}');

	expect(await call().result).toEqual({ version: 2 });
});

test("turns a refusal into an error with its code and fields", async () => {
	const problem = {
		status: 400,
		code: "general.invalid_data",
		errors: [{ field: "email", code: "general.required" }],
	};
	answer = (_, response) =>
		response
			.writeHead(400, { "Content-Type": "application/problem+json" })
			.end(JSON.stringify(problem));

	const error = await errorOf(call().result);

	expect(error).toMatchObject({ status: 400, code: "general.invalid_data" });
	expect(error.fieldErrors).toEqual(problem.errors);
});

test("a failure of the API has a status and no code", async () => {
	answer = (_, response) => response.writeHead(500, { "Content-Type": "text/html" }).end("<p>");

	expect(await errorOf(call().result)).toMatchObject({ status: 500, code: undefined });
});

test.each([
	["is down", () => ({ apiUrl: "http://127.0.0.1:1" })],
	["does not answer in time", () => ({ timeoutMs: 50 })],
])("answers 503 when the API %s", async (_, settings) => {
	answer = () => {};

	expect(await errorOf(call({}, settings()).result)).toMatchObject({
		status: 503,
		code: undefined,
	});
});

test("does not log what the person searched for", async () => {
	await errorOf(call({}, { apiUrl: "http://127.0.0.1:1" }).result);

	expect(vi.mocked(console.error).mock.calls.flat().join(" ")).not.toContain("ewa");
});
