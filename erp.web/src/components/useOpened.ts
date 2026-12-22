import { useState } from "react";

/**
 * The data from the moment a window opened. What comes later from the background does not change it, because an old text
 * sent with a new version would silently take back a change of somebody else.
 */
export function useOpened<Data>(current: Data, onRead: () => Promise<Data | undefined>) {
	const [opened, setOpened] = useState(current);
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
