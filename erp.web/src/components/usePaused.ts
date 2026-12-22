import { useEffect, useState } from "react";

/** The text after a short pause in typing. */
export function usePaused(text: string) {
	const [paused, setPaused] = useState(text);
	useEffect(() => {
		const pause = setTimeout(() => setPaused(text), 250);
		return () => clearTimeout(pause);
	}, [text]);
	return paused;
}
