import { ApiError } from "#/api/ApiError";

/** Key of the query about the signed-in person. */
export const ME_KEY = ["me"] as const;

export function isSignedOut(error: unknown) {
	return error instanceof ApiError && error.code === "general.not_signed_in";
}

/** What this person may do has changed while the page was open, so the page has to be loaded anew. */
export function leaveWhenRefused(error: unknown) {
	leaveWhenSignedOut(error);
	const temporary = error instanceof ApiError && error.code === "account.password_change_required";
	if (typeof window !== "undefined" && temporary) {
		const { pathname, search, hash } = window.location;
		const params = new URLSearchParams({ redirect: pathname + search + hash });
		window.location.replace(`/change-password?${params}`);
	}
}

/**
 * The session ended while the page was open. Loading the sign-in page anew also clears everything
 * the page remembers. The page itself asks who is signed in, so there the answer is no surprise.
 */
function leaveWhenSignedOut(error: unknown) {
	if (typeof window === "undefined" || !isSignedOut(error)) {
		return;
	}
	const { pathname, search, hash } = window.location;
	if (pathname !== "/sign-in") {
		const params = new URLSearchParams({ redirect: pathname + search + hash, reason: "expired" });
		window.location.replace(`/sign-in?${params}`);
	}
}
