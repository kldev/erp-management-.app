import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import type { CreateCategoryRequest, RenameCategoryRequest } from "#/api/generated/models";
import {
	changeCategoryActiveFn,
	createCategoryFn,
	listCategoriesFn,
	listProductsFn,
	renameCategoryFn,
} from "#/features/catalog/catalog.functions";
import type { ActiveChange, ProductFilters } from "#/features/catalog/schemas";

/** Every query of the catalog starts with it: products show the names of categories, so they change together. */
const CATALOG_KEY = ["catalog"];

export const categoriesQuery = queryOptions({
	queryKey: [...CATALOG_KEY, "categories"],
	queryFn: () => listCategoriesFn(),
	// The browser does not ask again for what has just come with the page.
	staleTime: 5_000,
});

export function productsQuery(filters: ProductFilters) {
	return queryOptions({
		queryKey: [...CATALOG_KEY, "products", "list", filters],
		queryFn: () => listProductsFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		staleTime: 5_000,
	});
}

export function useCreateCategory() {
	return useCategoryChange((data: CreateCategoryRequest) => createCategoryFn({ data }));
}

export function useRenameCategory(id: string) {
	return useCategoryChange((body: RenameCategoryRequest) =>
		renameCategoryFn({ data: { id, body } }),
	);
}

export function useChangeCategoryActive(id: string) {
	return useCategoryChange((body: ActiveChange) => changeCategoryActiveFn({ data: { id, body } }));
}

function useCategoryChange<Change, Answer>(send: (change: Change) => Promise<Answer>) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: send,
		// Awaited, so the row already shows the new data when its button works again.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: CATALOG_KEY }),
	});
}
