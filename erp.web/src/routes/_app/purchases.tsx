import { createFileRoute } from "@tanstack/react-router";
import { PurchasesPage } from "#/features/purchases/PurchasesPage";
import { purchasesQuery } from "#/features/purchases/purchaseQueries";
import { purchaseFiltersSchema } from "#/features/purchases/schemas";
import { loadPage } from "#/features/shell/loadPage";
import { supplierQuery } from "#/features/suppliers/supplierQueries";

export const Route = createFileRoute("/_app/purchases")({
	staticData: { title: "Purchases", group: "Purchasing", permission: "purchases.read" },
	validateSearch: purchaseFiltersSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "purchases.read", () => {
			const { supplierId } = deps;
			return Promise.all([
				queryClient.query(purchasesQuery(deps)),
				// Only its name is missing when this fails.
				supplierId &&
					loadPage(queryClient, "suppliers.manage", () =>
						queryClient.query(supplierQuery(supplierId)),
					).catch(() => undefined),
			]);
		}),
	component: PurchasesRoute,
});

function PurchasesRoute() {
	const navigate = Route.useNavigate();
	return (
		<PurchasesPage
			filters={Route.useSearch()}
			onFilter={(change, options) =>
				navigate({ search: (filters) => ({ ...filters, page: undefined, ...change }), ...options })
			}
		/>
	);
}
