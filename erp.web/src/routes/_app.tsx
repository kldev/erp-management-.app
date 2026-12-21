import { createFileRoute, Outlet, redirect } from "@tanstack/react-router";
import { AppLayout } from "#/features/shell/AppLayout";
import "#/features/shell/staticData";
import { requireMe, returnFrom } from "#/features/auth/requireMe";

/** Everything below is only for a signed-in person with a password of their own. */
export const Route = createFileRoute("/_app")({
	beforeLoad: async ({ context, location }) => {
		const me = await requireMe(context.queryClient, location.href);
		if (me.mustChangePassword) {
			throw redirect({
				to: "/change-password",
				search: { redirect: returnFrom(location.href) },
			});
		}
	},
	head: ({ matches }) => ({ meta: [{ title: `${matches.at(-1)?.staticData.title} – ERP` }] }),
	component: () => (
		<AppLayout>
			<Outlet />
		</AppLayout>
	),
});
