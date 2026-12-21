import {
	keepPreviousData,
	queryOptions,
	useIsMutating,
	useMutation,
	useQueryClient,
} from "@tanstack/react-query";
import type { ActiveChange } from "#/api/activeChange";
import type {
	ChangeCustomerAddressRequest,
	ChangeCustomerDetailsRequest,
	ChangeCustomerEmailRequest,
	ChangeCustomerPhoneRequest,
	CreateCustomerRequest,
} from "#/api/generated/models";
import {
	changeCustomerActiveFn,
	changeCustomerAddressFn,
	changeCustomerDetailsFn,
	changeCustomerEmailFn,
	changeCustomerPhoneFn,
	createCustomerFn,
	getCustomerFn,
	listCustomersFn,
} from "#/features/customers/customers.functions";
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

/** Only active customers, because others cannot have new documents. */
export function customerChoiceQuery(search: string | undefined) {
	return {
		queryKey: [...CUSTOMERS_KEY, "choice", search],
		queryFn: () => listCustomersFn({ data: { search, status: "active" } }),
	};
}

export function customerQuery(id: string) {
	return queryOptions({
		queryKey: [...CUSTOMERS_KEY, "one", id],
		queryFn: () => getCustomerFn({ data: id }),
		staleTime: 5_000,
	});
}

export function useCreateCustomer() {
	return useCustomerChange((data: CreateCustomerRequest) => createCustomerFn({ data }));
}

export function useChangeCustomerDetails(id: string) {
	return useCustomerChange(
		(body: ChangeCustomerDetailsRequest) => changeCustomerDetailsFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeCustomerAddress(id: string) {
	return useCustomerChange(
		(body: ChangeCustomerAddressRequest) => changeCustomerAddressFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeCustomerEmail(id: string) {
	return useCustomerChange(
		(body: ChangeCustomerEmailRequest) => changeCustomerEmailFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeCustomerPhone(id: string) {
	return useCustomerChange(
		(body: ChangeCustomerPhoneRequest) => changeCustomerPhoneFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeCustomerActive(id: string) {
	return useCustomerChange(
		(body: ActiveChange) => changeCustomerActiveFn({ data: { id, body } }),
		changeKey(id),
	);
}

/** Two changes at once would go with the same version, and the second one would look like somebody else's. */
export function useIsChangingCustomer(id: string) {
	return useIsMutating({ mutationKey: changeKey(id) }) > 0;
}

const changeKey = (id: string) => [...CUSTOMERS_KEY, "change", id];

function useCustomerChange<Change, Answer>(
	send: (change: Change) => Promise<Answer>,
	mutationKey?: string[],
) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationKey,
		mutationFn: send,
		// Awaited, so the page already shows the new data when its button works again.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: CUSTOMERS_KEY }),
	});
}
