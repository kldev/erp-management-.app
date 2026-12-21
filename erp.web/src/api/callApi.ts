import { ApiError } from "#/api/ApiError";
import type { Problem } from "#/api/generated/models";

const SESSION_COOKIE = "erp.session";

export type Incoming = {
	apiUrl: string;
	/** Reads a header of the browser's request. */
	header: (name: string) => string | undefined;
	/** Passes a cookie of the API on to the browser. */
	setCookie: (cookie: string) => void;
	timeoutMs?: number;
};

/** One request to the API on behalf of the browser. */
export async function callApi<T>(path: string, init: RequestInit, incoming: Incoming): Promise<T> {
	try {
		const response = await fetch(new URL(path, incoming.apiUrl), {
			...init,
			headers: headersFor(init, incoming),
			redirect: "error",
			signal: AbortSignal.timeout(incoming.timeoutMs ?? 15_000),
		});
		for (const cookie of response.headers.getSetCookie()) {
			if (cookie.startsWith(`${SESSION_COOKIE}=`)) {
				incoming.setCookie(cookie);
			}
		}
		if (!response.ok) {
			throw new ApiError(response.status, await problemOf(response));
		}
		return (response.status === 204 ? undefined : await response.json()) as T;
	} catch (error) {
		if (error instanceof ApiError) {
			throw error;
		}
		// No connection, no answer in time or an answer that cannot be read. The cause has no request body in it.
		console.error("The API did not answer", path.split("?")[0], error);
		throw new ApiError(503, null);
	}
}

function headersFor(init: RequestInit, incoming: Incoming) {
	const headers = new Headers(init.headers);
	headers.set("Accept", "application/json, application/problem+json");
	// Copied, never made up: the API refuses changes that did not start on our own pages.
	for (const name of ["Origin", "Sec-Fetch-Site"]) {
		const value = incoming.header(name);
		if (value !== undefined) {
			headers.set(name, value);
		}
	}
	const session = incoming
		.header("Cookie")
		?.split(";")
		.map((cookie) => cookie.trim())
		.find((cookie) => cookie.startsWith(`${SESSION_COOKIE}=`));
	if (session) {
		headers.set("Cookie", session);
	}
	return headers;
}

async function problemOf(response: Response): Promise<Problem | null> {
	const type = response.headers.get("Content-Type") ?? "";
	return type.includes("json") ? ((await response.json()) as Problem) : null;
}
