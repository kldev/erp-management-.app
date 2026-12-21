import { createServerFn } from "@tanstack/react-start";
import { me, signIn, signOut } from "#/api/generated/endpoints/auth/auth";
import { signInSchema } from "#/features/auth/schemas";

export const getMeFn = createServerFn({ method: "GET" }).handler(() => me());

/** The session cookie of the API goes to the browser with the answer of this function. */
export const signInFn = createServerFn({ method: "POST" })
	.validator(signInSchema)
	.handler(({ data }) => signIn(data));

export const signOutFn = createServerFn({ method: "POST" }).handler(() => signOut());
