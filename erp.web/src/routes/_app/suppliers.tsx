import { createFileRoute } from "@tanstack/react-router";
import { loadPage } from "#/features/shell/loadPage";
import { SuppliersPage } from "#/features/suppliers/SuppliersPage";
import { supplierFiltersSchema } from "#/features/suppliers/schemas";
import { suppliersQuery } from "#/features/suppliers/supplierQueries";

export const Route = createFileRoute("/_app/suppliers")({
	staticData: { title: "Suppliers", group: "Purchasing", permission: "suppliers.manage" },
	validateSearch: supplierFiltersSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "suppliers.manage", () => queryClient.query(suppliersQuery(deps))),
	component: SuppliersRoute,
});

function SuppliersRoute() {
	const navigate = Route.useNavigate();
	return (
		<SuppliersPage
			filters={Route.useSearch()}
			onFilter={(change, options) =>
				navigate({ search: (filters) => ({ ...filters, page: undefined, ...change }), ...options })
			}
		/>
	);
}
