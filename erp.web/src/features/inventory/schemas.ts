import { z } from "zod";
import { pageSchema } from "#/api/page";

/** The page of movements, kept in the address of the product. */
export const movementsPageSchema = z.object({ page: pageSchema.catch(undefined) });

/** The client puts the identifier in the path of the API, so nothing like "../" may pass. */
export const movementsSchema = movementsPageSchema.extend({ productId: z.guid() });
