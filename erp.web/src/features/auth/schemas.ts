import { z } from "zod";
import type { ChangePasswordRequest, SignInRequest } from "#/api/generated/models";
import { refusalText } from "#/texts/refusals";

/** Only presence: a hint about the format would say more than the API wants to. */
export const signInSchema = z.object({
	email: z.string().trim().min(1),
	password: z.string().min(1),
}) satisfies z.ZodType<SignInRequest>;

const password = z.string().min(1, refusalText("general.required"));

export const changePasswordSchema = z.object({
	currentPassword: password,
	newPassword: password,
}) satisfies z.ZodType<ChangePasswordRequest>;

/** The form. Only the API knows which passwords are good enough. */
export const newPasswordSchema = changePasswordSchema
	.extend({ repeatedPassword: password })
	.refine((value) => value.repeatedPassword === value.newPassword, {
		path: ["repeatedPassword"],
		message: "This is not the same as the new password.",
	});
