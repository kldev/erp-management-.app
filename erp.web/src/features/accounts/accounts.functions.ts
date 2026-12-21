import { createServerFn } from "@tanstack/react-start";
import { createAccount, listAccounts } from "#/api/generated/endpoints/accounts/accounts";
import { pageParams } from "#/api/page";
import { accountFiltersSchema, newAccountSchema } from "#/features/accounts/schemas";

export const listAccountsFn = createServerFn({ method: "GET" })
	.validator(accountFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listAccounts({ ...filters, ...pageParams(page) }));

export const createAccountFn = createServerFn({ method: "POST" })
	.validator(newAccountSchema)
	.handler(({ data }) => createAccount(data));
