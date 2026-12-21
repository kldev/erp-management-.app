import { createSerializationAdapter } from "@tanstack/react-router";
import type { CsrfMiddlewareOptions } from "@tanstack/react-start";
import { ApiError } from "#/api/ApiError";
import type { Problem } from "#/api/generated/models";

/** Without it an ApiError would reach the browser as a plain Error, without its code and fields. */
export const apiErrorAdapter = createSerializationAdapter({
	key: "erp-api-error",
	test: (value: unknown): value is ApiError => value instanceof ApiError,
	toSerializable: (error: ApiError) => ({ status: error.status, problem: error.problem }),
	fromSerializable: (value: { status: number; problem: Problem | null }) =>
		new ApiError(value.status, value.problem),
});

/**
 * Only our own pages may call server functions. The API checks changes again, but it never sees a
 * request refused here. Hosts are compared, not whole origins: behind a proxy the server gets plain HTTP.
 */
export const sameSiteOnly: CsrfMiddlewareOptions<unknown> = {
	filter: (ctx) => ctx.handlerType === "serverFn",
	origin: (origin, ctx) => hostOf(origin) === ctx.request.headers.get("host"),
};

function hostOf(url: string) {
	return URL.canParse(url) ? new URL(url).host : undefined;
}

/** A foreign page cannot add this header: the browser would first ask us, and we never agree. */
export function hasServerFnHeader(request: Request) {
	return request.headers.get("x-tsr-serverFn") === "true";
}

/** The browser's fetch for server functions. A front-end server that is down is an ApiError too. */
export const serverFnFetch: typeof fetch = async (input, init) => {
	const response = await fetch(input, init).catch((error) => {
		throw init?.signal?.aborted ? error : new ApiError(503, null);
	});
	// Answers of server functions carry this header, also when they are errors. Others come from a proxy.
	if (response.status >= 500 && !response.headers.has("x-tss-serialized")) {
		throw new ApiError(response.status, null);
	}
	return response;
};
