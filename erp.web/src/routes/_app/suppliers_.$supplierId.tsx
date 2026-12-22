import { useQuery } from "@tanstack/react-query";
import { createFileRoute, notFound, useParams } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";
import { latestPurchasesQuery } from "#/features/purchases/purchaseQueries";
import { loadPage } from "#/features/shell/loadPage";
import { SupplierPage } from "#/features/suppliers/SupplierPage";
import { supplierIdSchema } from "#/features/suppliers/schemas";
import { supplierQuery } from "#/features/suppliers/supplierQueries";

export const Route = createFileRoute("/_app/suppliers_/$supplierId")({
	staticData: {
		title: "Supplier",
		group: "Purchasing",
		parent: { title: "Suppliers", to: "/suppliers" },
		permission: "suppliers.manage",
		useName: useSupplierName,
	},
	beforeLoad: ({ params }) => {
		if (!supplierIdSchema.safeParse(params.supplierId).success) {
			throw notFound();
		}
	},
	loader: ({ context: { queryClient }, params }) =>
		loadPage(queryClient, "suppliers.manage", () =>
			Promise.all([
				queryClient.query(supplierQuery(params.supplierId)),
				// The section of the purchases shows its error itself.
				loadPage(queryClient, "purchases.read", () =>
					queryClient.query(latestPurchasesQuery(params.supplierId)),
				),
			]),
		),
	notFoundComponent: NotFoundPage,
	component: SupplierRoute,
});

function SupplierRoute() {
	const { supplierId } = Route.useParams();
	// Another supplier starts with nothing typed.
	return <SupplierPage key={supplierId} id={supplierId} />;
}

function useSupplierName(): string | undefined {
	const { supplierId = "" } = useParams({ strict: false });
	return useQuery(supplierQuery(supplierId)).data?.name;
}
