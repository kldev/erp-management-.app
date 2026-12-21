import {
	keepPreviousData,
	queryOptions,
	useIsMutating,
	useMutation,
	useQueryClient,
} from "@tanstack/react-query";
import type {
	AccountResponse,
	AccountRolesRequest,
	ChangeAccountRequest,
	CreateAccountRequest,
	TemporaryPasswordRequest,
	VersionResponse,
} from "#/api/generated/models";
import {
	changeAccountFn,
	changeRolesFn,
	changeStatusFn,
	createAccountFn,
	getAccountFn,
	giveTemporaryPasswordFn,
	listAccountsFn,
} from "#/features/accounts/accounts.functions";
import type { AccountFilters, StatusChange } from "#/features/accounts/schemas";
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
	return useAccountChange(id, (body: ChangeAccountRequest) =>
		changeAccountFn({ data: { id, body } }),
	);
}

export function useChangeRoles(id: string) {
	return useAccountChange(id, (body: AccountRolesRequest) => changeRolesFn({ data: { id, body } }));
}

export function useChangeStatus(id: string) {
	return useAccountChange(id, (body: StatusChange) => changeStatusFn({ data: { id, body } }));
}

export function useGiveTemporaryPassword(id: string) {
	return useAccountChange(
		id,
		(body: TemporaryPasswordRequest) => giveTemporaryPasswordFn({ data: { id, body } }),
		// The password itself must not stay among the data of the page.
		() => ({ mustChangePassword: true }),
	);
}

/** Two changes at once would go with the same version, and the second one would look like somebody else's. */
export function useIsChanging(id: string) {
	return useIsMutating({ mutationKey: changeKey(id) }) > 0;
}

const changeKey = (id: string) => [...ACCOUNTS_KEY, "change", id];

function useAccountChange<Change extends { version: number }>(
	id: string,
	send: (change: Change) => Promise<VersionResponse>,
	/** What is different in the account after the change. */
	result: (change: Change) => Partial<AccountResponse> = (change) => change,
) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationKey: changeKey(id),
		mutationFn: send,
		onSuccess: ({ version }, change) => {
			// At once, before the page could take the old data for newer than its own.
			if (isNextVersion(version, change.version)) {
				queryClient.setQueryData<AccountResponse>(
					accountQuery(id).queryKey,
					(account) => account && { ...account, ...result(change), version },
				);
			}
			queryClient.invalidateQueries({ queryKey: ACCOUNTS_KEY });
			// It may be the person's own name.
			queryClient.invalidateQueries({ queryKey: ME_KEY });
		},
	});
}

/**
 * Asking for what already is there succeeds also with an old version. A bigger step means that somebody has changed
 * something the person has not seen.
 */
export function isNextVersion(version: number, seen: number) {
	return version <= seen + 1;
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
