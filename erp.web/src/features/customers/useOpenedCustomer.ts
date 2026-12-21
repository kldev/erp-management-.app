import { useState } from "react";
import type { CustomerResponse } from "#/api/generated/models";

/**
 * The customer from the moment a window opened. Data that comes later from the background does not change it, because an
 * old text sent with a new version would silently take back a change of somebody else.
 */
export function useOpenedCustomer(
	customer: CustomerResponse,
	onRead: () => Promise<CustomerResponse | undefined>,
) {
	const [opened, setOpened] = useState(customer);
	const [stale, setStale] = useState(false);
	const [loading, setLoading] = useState(false);
	return {
		opened,
		/** Somebody else has saved first. */
		stale,
		loading,
		onStale: () => setStale(true),
		load: async () => {
			setLoading(true);
			const newest = await onRead();
			setLoading(false);
			if (newest) {
				setOpened(newest);
				setStale(false);
			}
			return newest;
		},
	};
}
