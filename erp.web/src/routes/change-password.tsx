import { createFileRoute } from "@tanstack/react-router";
import { z } from "zod";
import { AuthLayout } from "#/features/auth/AuthLayout";
import { useMe } from "#/features/auth/authQueries";
import { ChangePasswordPage } from "#/features/auth/ChangePasswordPage";
import { requireMe } from "#/features/auth/requireMe";
import { returnAddress } from "#/features/auth/returnAddress";
import { AppLayout } from "#/features/shell/AppLayout";

export const Route = createFileRoute("/change-password")({
	staticData: { title: "Change password" },
	validateSearch: z.object({ redirect: z.string().optional().catch(undefined) }),
	beforeLoad: async ({ context, location }) => {
		await requireMe(context.queryClient, location.href);
	},
	head: () => ({ meta: [{ title: "Change password – ERP" }] }),
	component: ChangePasswordRoute,
});

function ChangePasswordRoute() {
	const page = <ChangePasswordPage returnTo={returnAddress(Route.useSearch().redirect)} />;
	// With a temporary password there is nowhere else to go, so there is no menu either.
	return useMe().mustChangePassword ? (
		<AuthLayout>{page}</AuthLayout>
	) : (
		<AppLayout>
			<main className="grid max-w-xl gap-4 px-4 py-4.5 md:px-6">{page}</main>
		</AppLayout>
	);
}
