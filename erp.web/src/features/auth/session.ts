import { ApiError } from "#/api/ApiError";

export function isSignedOut(error: unknown) {
	return error instanceof ApiError && error.code === "general.not_signed_in";
}

/**
 * The session ended while the page was open. Loading the sign-in page anew also clears everything
 * the page remembers. The page itself asks who is signed in, so there the answer is no surprise.
 */
export function leaveWhenSignedOut(error: unknown) {
	if (typeof window === "undefined" || !isSignedOut(error)) {
		return;
	}
	const { pathname, search, hash } = window.location;
	if (pathname !== "/sign-in") {
		const params = new URLSearchParams({ redirect: pathname + search + hash, reason: "expired" });
		window.location.replace(`/sign-in?${params}`);
	}
}
