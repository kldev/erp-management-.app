import { z } from "zod";

/** The same for categories, products and customers. */
export const activeChangeSchema = z.object({ active: z.boolean(), version: z.int() });

export type ActiveChange = z.infer<typeof activeChangeSchema>;
