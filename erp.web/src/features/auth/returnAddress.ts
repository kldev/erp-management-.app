const HERE = "http://erp.invalid";

/** Where to go after signing in. A link to our own sign-in page must not lead to somebody else's page. */
export function returnAddress(value: string | undefined): string {
	if (!value || !URL.canParse(value, HERE)) {
		return "/";
	}
	const url = new URL(value, HERE);
	const address = url.pathname + url.search + url.hash;
	// "/.//host" stays on our origin, but the path it leaves is an address of a foreign host.
	const ours = url.origin === HERE && !address.startsWith("//");
	return ours && url.pathname !== "/sign-in" ? address : "/";
}
