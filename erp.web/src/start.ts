import { createCsrfMiddleware, createMiddleware, createStart } from "@tanstack/react-start";
import { apiErrorAdapter, hasServerFnHeader, sameSiteOnly, serverFnFetch } from "#/api/boundary";

const csrfMiddleware = createCsrfMiddleware(sameSiteOnly);

const headerMiddleware = createMiddleware().server((ctx) =>
	ctx.handlerType === "serverFn" && !hasServerFnHeader(ctx.request)
		? new Response("Forbidden", { status: 403 })
		: ctx.next(),
);

/** Pages and answers belong to one person, so nothing on the way may keep them. */
const noStoreMiddleware = createMiddleware().server(async (ctx) => {
	const result = await ctx.next();
	result.response.headers.set("Cache-Control", "no-store");
	return result;
});

export const startInstance = createStart(() => ({
	requestMiddleware: [noStoreMiddleware, csrfMiddleware, headerMiddleware],
	serializationAdapters: [apiErrorAdapter],
	serverFns: { fetch: serverFnFetch },
}));
