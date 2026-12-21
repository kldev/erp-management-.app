import { createFileRoute, redirect } from "@tanstack/react-router";
import { z } from "zod";
import { meQuery } from "#/features/auth/authQueries";
import { returnAddress } from "#/features/auth/returnAddress";
import { SignInPage } from "#/features/auth/SignInPage";

const searchSchema = z.object({
	redirect: z.string().optional().catch(undefined),
	reason: z.literal("expired").optional().catch(undefined),
});

export const Route = createFileRoute("/sign-in")({
	validateSearch: searchSchema,
	beforeLoad: async ({ context, search }) => {
		// When the API is down, the form still shows, and signing in says what is wrong.
		const me = await context.queryClient.query(meQuery).catch(() => null);
		if (me) {
			throw redirect({ href: returnAddress(search.redirect) });
		}
	},
	head: () => ({ meta: [{ title: "Sign in – ERP" }] }),
	component: SignInRoute,
});

function SignInRoute() {
	const { redirect, reason } = Route.useSearch();
	return <SignInPage returnTo={returnAddress(redirect)} expired={reason === "expired"} />;
}
