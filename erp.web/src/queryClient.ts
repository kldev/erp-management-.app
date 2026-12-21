import { MutationCache, QueryCache, QueryClient } from "@tanstack/react-query";
import { ApiError } from "#/api/ApiError";
import { leaveWhenSignedOut } from "#/features/auth/session";

/** One for each request on the server: a shared one would show the data of one person to another. */
export function createQueryClient() {
	return new QueryClient({
		queryCache: new QueryCache({ onError: leaveWhenSignedOut }),
		mutationCache: new MutationCache({ onError: leaveWhenSignedOut }),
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
}
