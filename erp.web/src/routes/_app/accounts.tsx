import { createFileRoute } from "@tanstack/react-router";
import { AccountsPage } from "#/features/accounts/AccountsPage";
import { accountsQuery } from "#/features/accounts/accountQueries";
import { accountFiltersSchema } from "#/features/accounts/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/accounts")({
	staticData: { title: "Accounts", group: "Administration", permission: "accounts.manage" },
	validateSearch: accountFiltersSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "accounts.manage", () => queryClient.query(accountsQuery(deps))),
	component: AccountsRoute,
});

function AccountsRoute() {
	const navigate = Route.useNavigate();
	return (
		<AccountsPage
			filters={Route.useSearch()}
			onFilter={(change, options) =>
				navigate({ search: (filters) => ({ ...filters, page: undefined, ...change }), ...options })
			}
		/>
	);
}
