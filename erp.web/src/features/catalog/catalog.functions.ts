import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import {
	activateCategory,
	createCategory,
	createProduct,
	deactivateCategory,
	listCategories,
	listProducts,
	renameCategory,
} from "#/api/generated/endpoints/catalog/catalog";
import { pageParams } from "#/api/page";
import {
	activeChangeSchema,
	catalogIdSchema,
	categoryChangeSchema,
	categorySchema,
	productFiltersSchema,
	productSchema,
} from "#/features/catalog/schemas";

export const listCategoriesFn = createServerFn({ method: "GET" }).handler(() => listCategories());

export const createCategoryFn = createServerFn({ method: "POST" })
	.validator(categorySchema)
	.handler(({ data }) => createCategory(data));

export const renameCategoryFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: catalogIdSchema, body: categoryChangeSchema }))
	.handler(({ data: { id, body } }) => renameCategory(id, body));

export const changeCategoryActiveFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: catalogIdSchema, body: activeChangeSchema }))
	.handler(({ data: { id, body } }) => {
		const { active, version } = body;
		return active ? activateCategory(id, { version }) : deactivateCategory(id, { version });
	});

export const listProductsFn = createServerFn({ method: "GET" })
	.validator(productFiltersSchema)
	.handler(({ data: { search, category, status, page } }) =>
		listProducts({
			search,
			categoryId: category,
			active: status && status === "active",
			...pageParams(page),
		}),
	);

export const createProductFn = createServerFn({ method: "POST" })
	.validator(productSchema)
	.handler(({ data }) => createProduct(data));
