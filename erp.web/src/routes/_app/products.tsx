import { createFileRoute } from "@tanstack/react-router";
import { categoriesQuery, productsQuery } from "#/features/catalog/catalogQueries";
import { ProductsPage } from "#/features/catalog/ProductsPage";
import { productFiltersSchema } from "#/features/catalog/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/products")({
	staticData: { title: "Products", group: "Warehouse", permission: "catalog.read" },
	validateSearch: productFiltersSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "catalog.read", () =>
			Promise.all([queryClient.query(productsQuery(deps)), queryClient.query(categoriesQuery)]),
		),
	component: ProductsRoute,
});

function ProductsRoute() {
	const navigate = Route.useNavigate();
	return (
		<ProductsPage
			filters={Route.useSearch()}
			onFilter={(change, options) =>
				navigate({ search: (filters) => ({ ...filters, page: undefined, ...change }), ...options })
			}
		/>
	);
}
