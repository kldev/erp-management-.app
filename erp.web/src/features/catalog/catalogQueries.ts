import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import type {
	CreateCategoryRequest,
	CreateProductRequest,
	RenameCategoryRequest,
} from "#/api/generated/models";
import {
	changeCategoryActiveFn,
	createCategoryFn,
	createProductFn,
	listCategoriesFn,
	listProductsFn,
	renameCategoryFn,
} from "#/features/catalog/catalog.functions";
import type { ActiveChange, ProductFilters } from "#/features/catalog/schemas";

/** Every query of the catalog starts with it: products show the names of categories, so they change together. */
const CATALOG_KEY = ["catalog"];
const PRODUCTS_KEY = [...CATALOG_KEY, "products"];

export const categoriesQuery = queryOptions({
	queryKey: [...CATALOG_KEY, "categories"],
	queryFn: () => listCategoriesFn(),
	// The browser does not ask again for what has just come with the page.
	staleTime: 5_000,
});

export function productsQuery(filters: ProductFilters) {
	return queryOptions({
		queryKey: [...PRODUCTS_KEY, "list", filters],
		queryFn: () => listProductsFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		staleTime: 5_000,
	});
}

export function useCreateCategory() {
	return useCatalogChange((data: CreateCategoryRequest) => createCategoryFn({ data }));
}

export function useRenameCategory(id: string) {
	return useCatalogChange((body: RenameCategoryRequest) =>
		renameCategoryFn({ data: { id, body } }),
	);
}

export function useChangeCategoryActive(id: string) {
	return useCatalogChange((body: ActiveChange) => changeCategoryActiveFn({ data: { id, body } }));
}

export function useCreateProduct() {
	return useCatalogChange((data: CreateProductRequest) => createProductFn({ data }), PRODUCTS_KEY);
}

function useCatalogChange<Change, Answer>(
	send: (change: Change) => Promise<Answer>,
	changed = CATALOG_KEY,
) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: send,
		// Awaited, so the row already shows the new data when its button works again.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: changed }),
	});
}
