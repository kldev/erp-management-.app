import { keepPreviousData, queryOptions } from "@tanstack/react-query";
import { listCustomersFn } from "#/features/customers/customers.functions";
import type { CustomerFilters } from "#/features/customers/schemas";

const CUSTOMERS_KEY = ["customers"];

export function customersQuery(filters: CustomerFilters) {
	return queryOptions({
		queryKey: [...CUSTOMERS_KEY, "list", filters],
		queryFn: () => listCustomersFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		// The browser does not ask again for what has just come with the page.
		staleTime: 5_000,
	});
}
