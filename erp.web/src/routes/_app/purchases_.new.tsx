import { createFileRoute } from "@tanstack/react-router";
import { NewPurchasePage } from "#/features/purchases/NewPurchasePage";
import { newPurchaseSearchSchema } from "#/features/purchases/schemas";
import { loadPage } from "#/features/shell/loadPage";
import { supplierQuery } from "#/features/suppliers/supplierQueries";

export const Route = createFileRoute("/_app/purchases_/new")({
	staticData: {
		title: "New purchase",
		group: "Purchasing",
		parent: { title: "Purchases", to: "/purchases" },
		permission: "purchases.manage",
	},
	validateSearch: newPurchaseSearchSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps: { supplierId } }) =>
		loadPage(queryClient, "purchases.manage", async () => {
			// Without this supplier the person chooses another one.
			await (supplierId && queryClient.query(supplierQuery(supplierId)).catch(() => undefined));
		}),
	component: NewPurchaseRoute,
});

function NewPurchaseRoute() {
	const { supplierId } = Route.useSearch();
	return <NewPurchasePage key={supplierId} supplierId={supplierId} />;
}
