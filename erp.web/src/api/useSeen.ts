import { useEffect, useState } from "react";
import { isNextVersion } from "#/api/version";

type Options<T> = {
	/** The newest known data. */
	current: T;
	/** Something has been entered and not saved yet. */
	typed: boolean;
	/** Reads the newest data again. */
	onLoad: () => Promise<T | undefined>;
};

/**
 * The data the person has seen, with the version that goes back with a change. Data that comes later from the background
 * does not replace what has been entered, so a change of somebody else is noticed at saving.
 */
export function useSeen<T extends { version: number }>({ current, typed, onLoad }: Options<T>) {
	const [seen, setSeen] = useState(current);
	const [stale, setStale] = useState(false);
	const [loads, setLoads] = useState(0);

	useEffect(() => {
		if (!typed) {
			// The same version may be written in another way than it was typed, e.g. 80.00 and not 80.
			setSeen((before) => (current.version >= before.version ? current : before));
		}
	}, [current, typed]);

	return {
		seen,
		/** Somebody else has saved first. */
		stale,
		/** A key for the forms. Loaded data replaces everything entered, also when only the version is different. */
		loads,
		onSaved: (change: Partial<T>, version: number) => {
			if (isNextVersion(version, seen.version)) {
				setSeen((before) => ({ ...before, ...change, version }));
			} else {
				setStale(true);
			}
		},
		onStale: () => setStale(true),
		load: async () => {
			const newest = await onLoad();
			if (newest) {
				setSeen(newest);
				setStale(false);
				setLoads((before) => before + 1);
			}
			return newest !== undefined;
		},
	};
}
