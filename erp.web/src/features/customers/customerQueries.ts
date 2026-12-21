import { keepPreviousData, queryOptions, useMutation, useQueryClient } from "@tanstack/react-query";
import type { CreateCustomerRequest } from "#/api/generated/models";
import { createCustomerFn, listCustomersFn } from "#/features/customers/customers.functions";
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

export function useCreateCustomer() {
	const queryClient = useQueryClient();
	return useMutation({
		mutationFn: (data: CreateCustomerRequest) => createCustomerFn({ data }),
		// Awaited, so the page already shows the new data when its button works again.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: CUSTOMERS_KEY }),
	});
}
