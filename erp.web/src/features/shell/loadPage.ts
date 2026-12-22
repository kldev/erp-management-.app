import type { QueryClient } from "@tanstack/react-query";
import { notFound } from "@tanstack/react-router";
import { ApiError } from "#/api/ApiError";
import type { Permission } from "#/api/generated/models";
import { meQuery } from "#/features/auth/authQueries";

/**
 * Starts reading the data of a page. The server waits for it, so the page comes with the data. The browser does not
 * wait: the page opens at once and shows that it is loading.
 */
export async function loadPage(
	queryClient: QueryClient,
	/** Without it every signed-in person may open the page. */
	permission: Permission | undefined,
	load: () => Promise<unknown>,
) {
	const { permissions } = await queryClient.query(meQuery);
	if (permission && !permissions.includes(permission)) {
		return;
	}
	// The page asks again and shows the error itself. Only the status of the answer is decided here.
	const loading = load().catch((error: unknown) => error);
	if (import.meta.env.SSR) {
		const error = await loading;
		if (error instanceof ApiError && error.status === 404) {
			throw notFound();
		}
	}
}
