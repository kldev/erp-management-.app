import { queryOptions, useMutation, useQueryClient, useSuspenseQuery } from "@tanstack/react-query";
import type { SignInRequest } from "#/api/generated/models";
import { getMeFn, signInFn, signOutFn } from "#/features/auth/auth.functions";

export const meQuery = queryOptions({
	queryKey: ["me"],
	queryFn: () => getMeFn(),
	staleTime: 60_000,
});

/** The signed-in person. Only for screens behind the sign-in check, which has already loaded it. */
export function useMe() {
	return useSuspenseQuery(meQuery).data;
}

export function useSignIn() {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (data: SignInRequest) => signInFn({ data }),
		onSuccess: () => queryClient.clear(),
	});
}

export function useSignOut() {
	return useMutation({
		mutationFn: () => signOutFn(),
		// Loading the page anew leaves nothing of this person in memory.
		onSuccess: () => window.location.replace("/sign-in"),
	});
}
