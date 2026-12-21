import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { categoriesQuery, productQuery } from "#/features/catalog/catalogQueries";
import { ProductPage } from "#/features/catalog/ProductPage";
import { catalogIdSchema } from "#/features/catalog/schemas";
import { movementsQuery } from "#/features/inventory/inventoryQueries";
import { movementsPageSchema } from "#/features/inventory/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/products_/$productId")({
	staticData: {
		title: "Product",
		group: "Warehouse",
		parent: { title: "Products", to: "/products" },
		permission: "catalog.read",
		useName: useProductName,
	},
	validateSearch: movementsPageSchema,
	loaderDeps: ({ search }) => search,
	beforeLoad: ({ params }) => {
		if (!catalogIdSchema.safeParse(params.productId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params, deps }) =>
		loadPage(queryClient, "catalog.read", () =>
			Promise.all([
				queryClient.query(productQuery(params.productId)),
				queryClient.query(categoriesQuery),
				queryClient.query(movementsQuery(params.productId, deps.page)),
			]),
		),
	notFoundComponent: NotFoundPage,
	component: ProductRoute,
});

function ProductRoute() {
	const { productId } = Route.useParams();
	const { page } = Route.useSearch();
	const navigate = Route.useNavigate();
	return (
		<ProductPage
			// Another product starts with nothing typed.
			key={productId}
			id={productId}
			page={page}
			// The table is low on the page, and the person is looking at it.
			onPage={(next) => navigate({ search: { page: next }, resetScroll: false })}
		/>
	);
}

function useProductName(): string | undefined {
	const { productId = "" } = useParams({ strict: false });
	return useQuery(productQuery(productId)).data?.name;
}
