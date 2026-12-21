import { z } from "zod";
import type { SignInRequest } from "#/api/generated/models";

/** Only presence: a hint about the format would say more than the API wants to. */
export const signInSchema = z.object({
	email: z.string().trim().min(1),
	password: z.string().min(1),
}) satisfies z.ZodType<SignInRequest>;
