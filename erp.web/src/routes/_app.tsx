import { createFileRoute, Outlet, redirect } from "@tanstack/react-router";
import { meQuery } from "#/features/auth/authQueries";
import { isSignedOut } from "#/features/auth/session";

/** Everything below is only for a signed-in person. */
export const Route = createFileRoute("/_app")({
	beforeLoad: async ({ context, location }) => {
		try {
			await context.queryClient.query(meQuery);
		} catch (error) {
			if (isSignedOut(error)) {
				throw redirect({
					to: "/sign-in",
					search: { redirect: location.href === "/" ? undefined : location.href },
				});
			}
			throw error;
		}
	},
	component: Outlet,
});
