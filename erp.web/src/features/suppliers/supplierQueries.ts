import {
	keepPreviousData,
	queryOptions,
	useIsMutating,
	useMutation,
	useQueryClient,
} from "@tanstack/react-query";
import type { ActiveChange } from "#/api/activeChange";
import type {
	ChangeSupplierAddressRequest,
	ChangeSupplierDetailsRequest,
	ChangeSupplierEmailRequest,
	ChangeSupplierPhoneRequest,
	CreateSupplierRequest,
} from "#/api/generated/models";
import type { SupplierFilters } from "#/features/suppliers/schemas";
import {
	changeSupplierActiveFn,
	changeSupplierAddressFn,
	changeSupplierDetailsFn,
	changeSupplierEmailFn,
	changeSupplierPhoneFn,
	createSupplierFn,
	getSupplierFn,
	listSuppliersFn,
} from "#/features/suppliers/suppliers.functions";

const SUPPLIERS_KEY = ["suppliers"];

export function suppliersQuery(filters: SupplierFilters) {
	return queryOptions({
		queryKey: [...SUPPLIERS_KEY, "list", filters],
		queryFn: () => listSuppliersFn({ data: filters }),
		// The rows stay in place until the next ones come.
		placeholderData: keepPreviousData,
		// The browser does not ask again for what has just come with the page.
		staleTime: 5_000,
	});
}

/** Only active suppliers, because others cannot have new purchases. */
export function supplierChoiceQuery(search: string | undefined) {
	return {
		queryKey: [...SUPPLIERS_KEY, "choice", search],
		queryFn: () => listSuppliersFn({ data: { search, status: "active" } }),
	};
}

export function supplierQuery(id: string) {
	return queryOptions({
		queryKey: [...SUPPLIERS_KEY, "one", id],
		queryFn: () => getSupplierFn({ data: id }),
		staleTime: 5_000,
	});
}

export function useCreateSupplier() {
	return useSupplierChange((data: CreateSupplierRequest) => createSupplierFn({ data }));
}

export function useChangeSupplierDetails(id: string) {
	return useSupplierChange(
		(body: ChangeSupplierDetailsRequest) => changeSupplierDetailsFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeSupplierAddress(id: string) {
	return useSupplierChange(
		(body: ChangeSupplierAddressRequest) => changeSupplierAddressFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeSupplierEmail(id: string) {
	return useSupplierChange(
		(body: ChangeSupplierEmailRequest) => changeSupplierEmailFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeSupplierPhone(id: string) {
	return useSupplierChange(
		(body: ChangeSupplierPhoneRequest) => changeSupplierPhoneFn({ data: { id, body } }),
		changeKey(id),
	);
}

export function useChangeSupplierActive(id: string) {
	return useSupplierChange(
		(body: ActiveChange) => changeSupplierActiveFn({ data: { id, body } }),
		changeKey(id),
	);
}

/** Two changes at once would go with the same version, and the second one would look like somebody else's. */
export function useIsChangingSupplier(id: string) {
	return useIsMutating({ mutationKey: changeKey(id) }) > 0;
}

const changeKey = (id: string) => [...SUPPLIERS_KEY, "change", id];

function useSupplierChange<Change, Answer>(
	send: (change: Change) => Promise<Answer>,
	mutationKey?: string[],
) {
	const queryClient = useQueryClient();
	return useMutation({
		mutationKey,
		mutationFn: send,
		// Awaited, so the page already shows the new data when its button works again.
		onSuccess: () => queryClient.invalidateQueries({ queryKey: SUPPLIERS_KEY }),
	});
}
