import { createServerOnlyFn } from "@tanstack/react-start";
import { appendResponseHeader, getRequestHeader } from "@tanstack/react-start/server";
import { callApi } from "#/api/callApi";

const callFromServer = createServerOnlyFn((path: string, init: RequestInit) =>
	callApi<unknown>(path, init, {
		apiUrl: process.env.ERP_API_URL ?? "http://127.0.0.1:8080",
		header: (name) => getRequestHeader(name),
		setCookie: (cookie) => appendResponseHeader("Set-Cookie", cookie),
	}),
);

/** Used by the generated client. Works only on the server: in a browser it throws. */
export function request<T>(path: string, init: RequestInit): Promise<T> {
	return callFromServer(path, init) as Promise<T>;
}
