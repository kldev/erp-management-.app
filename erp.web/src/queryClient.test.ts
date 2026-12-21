import { MutationObserver } from "@tanstack/react-query";
import { expect, test } from "vitest";
import { ApiError } from "#/api/ApiError";
import type { RefusalCode } from "#/api/generated/models";
import { ME_KEY } from "#/features/auth/session";
import { createQueryClient } from "#/queryClient";

test.each<[RefusalCode, boolean]>([
	["general.not_allowed", true],
	["account.own_roles", false],
])("after %s asks again what the person may do: %s", async (code, asksAgain) => {
	const queryClient = createQueryClient();
	queryClient.setQueryData(ME_KEY, { permissions: [] });
	const mutation = new MutationObserver(queryClient, {
		mutationFn: () => Promise.reject(new ApiError(403, { status: 403, code })),
	});

	await expect(mutation.mutate()).rejects.toBeInstanceOf(ApiError);

	expect(queryClient.getQueryState(ME_KEY)?.isInvalidated).toBe(asksAgain);
});
