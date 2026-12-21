import { z } from "zod";

export const PAGE_SIZE = 20;

/** The page in the address, counted from 1. A wrong one is the first page. */
export const pageSchema = z.coerce.number<number>().int().min(1).max(10_000).optional();

/** The API counts pages from 0. */
export function pageParams(page = 1) {
	return { page: page - 1, size: PAGE_SIZE };
}
