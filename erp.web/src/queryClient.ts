import { MutationCache, QueryCache, QueryClient } from "@tanstack/react-query";
import { ApiError } from "#/api/ApiError";
import { leaveWhenRefused, ME_KEY } from "#/features/auth/session";

/** One for each request on the server: a shared one would show the data of one person to another. */
export function createQueryClient() {
	const onError = (error: unknown) => {
		leaveWhenRefused(error);
		// Somebody may have changed the roles in the meantime, and then the menu is out of date.
		if (error instanceof ApiError && error.code === "general.not_allowed") {
			queryClient.invalidateQueries({ queryKey: ME_KEY });
		}
	};
	const queryClient = new QueryClient({
		queryCache: new QueryCache({ onError }),
		mutationCache: new MutationCache({ onError }),
		defaultOptions: {
			queries: {
				// A refusal stays a refusal. On the server a second try would only delay the page.
				retry: (failures, error) =>
					typeof window !== "undefined" &&
					failures < 1 &&
					error instanceof ApiError &&
					error.status >= 500,
			},
		},
	});
	return queryClient;
}
