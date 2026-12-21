import { createServerFn } from "@tanstack/react-start";
import { z } from "zod";
import { activeChangeSchema } from "#/api/activeChange";
import {
	activateCategory,
	activateProduct,
	changeProduct,
	createCategory,
	createProduct,
	deactivateCategory,
	deactivateProduct,
	getProduct,
	listCategories,
	listProducts,
	renameCategory,
} from "#/api/generated/endpoints/catalog/catalog";
import { pageParams } from "#/api/page";
import {
	catalogIdSchema,
	categoryChangeSchema,
	categorySchema,
	productChangeSchema,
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
	.handler(({ data: { search, category, status, stock, page } }) =>
		listProducts({
			search,
			categoryId: category,
			active: status && status === "active",
			lowStock: stock && stock === "low",
			...pageParams(page),
		}),
	);

export const createProductFn = createServerFn({ method: "POST" })
	.validator(productSchema)
	.handler(({ data }) => createProduct(data));

export const getProductFn = createServerFn({ method: "GET" })
	.validator(catalogIdSchema)
	.handler(({ data: id }) => getProduct(id));

export const changeProductFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: catalogIdSchema, body: productChangeSchema }))
	.handler(({ data: { id, body } }) => changeProduct(id, body));

export const changeProductActiveFn = createServerFn({ method: "POST" })
	.validator(z.object({ id: catalogIdSchema, body: activeChangeSchema }))
	.handler(({ data: { id, body } }) => {
		const { active, version } = body;
		return active ? activateProduct(id, { version }) : deactivateProduct(id, { version });
	});
