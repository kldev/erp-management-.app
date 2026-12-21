/**
 * Asking for what already is there succeeds also with an old version. A bigger step means that somebody has changed
 * something the person has not seen.
 */
export function isNextVersion(version: number, seen: number) {
	return version <= seen + 1;
}
