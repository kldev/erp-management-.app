import { createServerFn } from "@tanstack/react-start";
import { listAccounts } from "#/api/generated/endpoints/accounts/accounts";
import { pageParams } from "#/api/page";
import { accountFiltersSchema } from "#/features/accounts/schemas";

export const listAccountsFn = createServerFn({ method: "GET" })
	.validator(accountFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listAccounts({ ...filters, ...pageParams(page) }));
