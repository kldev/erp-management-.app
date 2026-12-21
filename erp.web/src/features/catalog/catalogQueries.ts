import {
	keepPreviousData,
	queryOptions,
	useIsMutating,
	useMutation,
	useQueryClient,
} from "@tanstack/react-query";
import type { ActiveChange } from "#/api/activeChange";
import type {
	ChangeProductRequest,
	CreateCategoryRequest,
	CreateProductRequest,
	RenameCategoryRequest,
} from "#/api/generated/models";
import {
	changeCategoryActiveFn,
	changeProductActiveFn,
	changeProductFn,
	createCategoryFn,
	createProductFn,
	getProductFn,
	listCategoriesFn,
	listProductsFn,
	renameCategoryFn,
} from "#/features/catalog/catalog.functions";
import type { ProductFilters } from "#/features/catalog/schemas";

/** Every query of the catalog starts with it: products show the names of categories, so they change together. */
const CATALOG_KEY = ["catalog"];
export const PRODUCTS_KEY = [...CATALOG_KEY, "products"];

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

/** Only active products, because others cannot be added to new documents. */
export function productChoiceQuery(search: string | undefined) {
	return {
		queryKey: [...PRODUCTS_KEY, "choice", search],
		queryFn: () => listProductsFn({ data: { search, status: "active" } }),
	};
}

export function productQuery(id: string) {
	return queryOptions({
		queryKey: [...PRODUCTS_KEY, "one", id],
		queryFn: () => getProductFn({ data: id }),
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

export function useChangeProduct(id: string) {
	return useCatalogChange(
		(body: ChangeProductRequest) => changeProductFn({ data: { id, body } }),
		PRODUCTS_KEY,
		changeKey(id),
	);
}

export function useChangeProductActive(id: string) {
	return useCatalogChange(
		(body: ActiveChange) => changeProductActiveFn({ data: { id, body } }),
		PRODUCTS_KEY,
		changeKey(id),
	);
}

/** Two changes at once would go with the same version, and the second one would look like somebody else's. */
export function useIsChangingProduct(id: string) {
	return useIsMutating({ mutationKey: changeKey(id) }) > 0;
}

const changeKey = (id: string) => [...PRODUCTS_KEY, "change", id];

function useCatalogChange<Change, Answer>(
	send: (change: Change) => Promise<Answer>,
	changed = CATALOG_KEY,
	mutationKey?: string[],
) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationKey,
		mutationFn: send,
		// Awaited, so the page already shows the new data when its button works again.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: changed }),
	});
}
