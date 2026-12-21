import type { QueryClient } from "@tanstack/react-query";
import { redirect } from "@tanstack/react-router";
import { meQuery } from "#/features/auth/authQueries";
import { isSignedOut } from "#/features/auth/session";

/** Returns the signed-in person. Anybody else goes to sign-in and comes back to the address after it. */
export async function requireMe(queryClient: QueryClient, address: string) {
	try {
		return await queryClient.query(meQuery);
	} catch (error) {
		if (isSignedOut(error)) {
			throw redirect({ to: "/sign-in", search: { redirect: returnFrom(address) } });
		}
		throw error;
	}
}

/** The start page is where people go anyway, so it is left out of the address. */
export function returnFrom(address: string) {
	return address === "/" ? undefined : address;
}
