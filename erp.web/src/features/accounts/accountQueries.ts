import { keepPreviousData, queryOptions } from "@tanstack/react-query";
import { listAccountsFn } from "#/features/accounts/accounts.functions";
import type { AccountFilters } from "#/features/accounts/schemas";

/** Every query about accounts starts with it, so a change can refresh all of them. */
const ACCOUNTS_KEY = ["accounts"];

export function accountsQuery(filters: AccountFilters) {
	return queryOptions({
		queryKey: [...ACCOUNTS_KEY, "list", filters],
		queryFn: () => listAccountsFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		// The browser does not ask again for what has just come with the page.
		staleTime: 5_000,
	});
}
