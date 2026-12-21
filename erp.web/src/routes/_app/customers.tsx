import { createFileRoute } from "@tanstack/react-router";
import { CustomersPage } from "#/features/customers/CustomersPage";
import { customersQuery } from "#/features/customers/customerQueries";
import { customerFiltersSchema } from "#/features/customers/schemas";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/customers")({
	staticData: { title: "Customers", group: "Sales", permission: "customers.read" },
	validateSearch: customerFiltersSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "customers.read", () => queryClient.query(customersQuery(deps))),
	component: CustomersRoute,
});

function CustomersRoute() {
	const navigate = Route.useNavigate();
	return (
		<CustomersPage
			filters={Route.useSearch()}
			onFilter={(change, options) =>
				navigate({ search: (filters) => ({ ...filters, page: undefined, ...change }), ...options })
			}
		/>
	);
}
