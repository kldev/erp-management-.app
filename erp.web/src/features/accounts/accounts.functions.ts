import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import {
	blockAccount,
	changeAccount,
	changeAccountRoles,
	createAccount,
	getAccount,
	giveTemporaryPassword,
	listAccounts,
	unblockAccount,
} from "#/api/generated/endpoints/accounts/accounts";
import { pageParams } from "#/api/page";
import {
	accountChangeSchema,
	accountFiltersSchema,
	accountIdSchema,
	newAccountSchema,
	passwordChangeSchema,
	rolesChangeSchema,
	statusChangeSchema,
} from "#/features/accounts/schemas";

export const listAccountsFn = createServerFn({ method: "GET" })
	.validator(accountFiltersSchema)
	.handler(({ data: { page, ...filters } }) => listAccounts({ ...filters, ...pageParams(page) }));

export const createAccountFn = createServerFn({ method: "POST" })
	.validator(newAccountSchema)
	.handler(({ data }) => createAccount(data));

export const getAccountFn = createServerFn({ method: "GET" })
	.validator(accountIdSchema)
	.handler(({ data: id }) => getAccount(id));

export const changeAccountFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: accountIdSchema, body: accountChangeSchema }))
	.handler(({ data: { id, body } }) => changeAccount(id, body));

export const changeRolesFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: accountIdSchema, body: rolesChangeSchema }))
	.handler(({ data: { id, body } }) => changeAccountRoles(id, body));

export const giveTemporaryPasswordFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: accountIdSchema, body: passwordChangeSchema }))
	.handler(({ data: { id, body } }) => giveTemporaryPassword(id, body));

export const changeStatusFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: accountIdSchema, body: statusChangeSchema }))
	.handler(({ data: { id, body } }) => {
		const { status, version } = body;
		return status === "blocked" ? blockAccount(id, { version }) : unblockAccount(id, { version });
	});
