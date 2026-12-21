import { z } from "zod";
import {
	type AccountRolesRequest,
	AccountStatus,
	type ChangeAccountRequest,
	type CreateAccountRequest,
	Role,
	type TemporaryPasswordRequest,
} from "#/api/generated/models";
import { pageSchema } from "#/api/page";
import { refusalText } from "#/texts/refusals";

export const SEARCH_LENGTH = 200;

/** Filters of the list, kept in the address. A wrong value is left out instead of breaking the page. */
export const accountFiltersSchema = z.object({
	// The router reads ?search=123 as a number.
	search: z.coerce.string<string>().max(SEARCH_LENGTH).optional().catch(undefined),
	status: z.enum(AccountStatus).optional().catch(undefined),
	role: z.enum(Role).optional().catch(undefined),
	page: pageSchema.catch(undefined),
});

export type AccountFilters = z.infer<typeof accountFiltersSchema>;

const required = refusalText("general.required");

/** Only presence. Everything else, e.g. the length of a password, is up to the API. */
export const accountDetailsSchema = z.object({
	name: z.string().trim().min(1, required),
	email: z.string().trim().min(1, required),
});

const rolesSchema = z.array(z.enum(Role)).min(1, refusalText("account.role_required"));

export const temporaryPasswordSchema = z.object({
	temporaryPassword: z.string().min(1, required),
});

export const newAccountSchema = accountDetailsSchema.extend({
	...temporaryPasswordSchema.shape,
	roles: rolesSchema,
}) satisfies z.ZodType<CreateAccountRequest>;

/** The client puts it in the path of the API, so nothing like "../" may pass. */
export const accountIdSchema = z.guid();

export const accountChangeSchema = accountDetailsSchema.extend({
	version: z.int(),
}) satisfies z.ZodType<ChangeAccountRequest>;

export const rolesChangeSchema = z.object({
	roles: rolesSchema,
	version: z.int(),
}) satisfies z.ZodType<AccountRolesRequest>;

export const passwordChangeSchema = temporaryPasswordSchema.extend({
	version: z.int(),
}) satisfies z.ZodType<TemporaryPasswordRequest>;

export const statusChangeSchema = z.object({ status: z.enum(AccountStatus), version: z.int() });

export type StatusChange = z.infer<typeof statusChangeSchema>;
