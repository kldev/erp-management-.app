import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import type {
	AccountResponse,
	ChangeAccountRequest,
	CreateAccountRequest,
} from "#/api/generated/models";
import {
	changeAccountFn,
	createAccountFn,
	getAccountFn,
	listAccountsFn,
} from "#/features/accounts/accounts.functions";
import type { AccountFilters } from "#/features/accounts/schemas";
import { ME_KEY } from "#/features/auth/session";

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

export function accountQuery(id: string) {
	return queryOptions({
		queryKey: [...ACCOUNTS_KEY, "one", id],
		queryFn: () => getAccountFn({ data: id }),
		staleTime: 5_000,
	});
}

export function useChangeAccount(id: string) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (body: ChangeAccountRequest) => changeAccountFn({ data: { id, body } }),
		onSuccess: ({ version }, change) => {
			// At once, before the page could take the old data for newer than its own.
			queryClient.setQueryData<AccountResponse>(
				accountQuery(id).queryKey,
				(account) => account && { ...account, ...change, version },
			);
			queryClient.invalidateQueries({ queryKey: ACCOUNTS_KEY });
			// It may be the person's own name.
			queryClient.invalidateQueries({ queryKey: ME_KEY });
		},
	});
}

export function useCreateAccount() {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (data: CreateAccountRequest) => createAccountFn({ data }),
		// Not awaited: the list refreshes behind the closed window.
		onSuccess: () => {
			queryClient.invalidateQueries({ queryKey: ACCOUNTS_KEY });
		},
	});
}
