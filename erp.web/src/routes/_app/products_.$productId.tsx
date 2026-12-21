import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { categoriesQuery, productQuery } from "#/features/catalog/catalogQueries";
import { ProductPage } from "#/features/catalog/ProductPage";
import { catalogIdSchema } from "#/features/catalog/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/products_/$productId")({
	staticData: {
		title: "Product",
		group: "Warehouse",
		parent: { title: "Products", to: "/products" },
		permission: "catalog.read",
		useName: useProductName,
	},
	beforeLoad: ({ params }) => {
		if (!catalogIdSchema.safeParse(params.productId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "catalog.read", () =>
			Promise.all([
				queryClient.query(productQuery(params.productId)),
				queryClient.query(categoriesQuery),
			]),
		),
	notFoundComponent: NotFoundPage,
	component: ProductRoute,
});

function ProductRoute() {
	const { productId } = Route.useParams();
	// Another product starts with nothing typed.
	return <ProductPage key={productId} id={productId} />;
}

function useProductName(): string | undefined {
	const { productId = "" } = useParams({ strict: false });
	return useQuery(productQuery(productId)).data?.name;
}
