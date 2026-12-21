import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { z } from "zod";
import { NotFoundPage } from "#/components/NotFoundPage";
import { AccountPage } from "#/features/accounts/AccountPage";
import { accountQuery } from "#/features/accounts/accountQueries";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/accounts_/$accountId")({
	staticData: {
		title: "Account",
		group: "Administration",
		parent: { title: "Accounts", to: "/accounts" },
		permission: "accounts.manage",
		useName: useAccountName,
	},
	beforeLoad: ({ params }) => {
		if (!z.guid().safeParse(params.accountId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "accounts.manage", () =>
			queryClient.query(accountQuery(params.accountId)),
		),
	notFoundComponent: NotFoundPage,
	component: AccountRoute,
});

function AccountRoute() {
	const { accountId } = Route.useParams();
	// Another account starts with nothing typed.
	return <AccountPage key={accountId} id={accountId} />;
}

function useAccountName(): string | undefined {
	const { accountId = "" } = useParams({ strict: false });
	return useQuery(accountQuery(accountId)).data?.name;
}
