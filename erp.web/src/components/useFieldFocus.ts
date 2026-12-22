import { useEffect, useRef, useState } from "react";

/** Moves the focus to a field of the form by its name, after the page has shown it. */
export function useFieldFocus() {
	const form = useRef<HTMLFormElement>(null);
	const [wanted, setWanted] = useState<{ name: string }>();
	useEffect(() => {
		if (wanted) {
			const field = form.current?.querySelector<HTMLElement>(
				`[name="${wanted.name}"]:not(:disabled)`,
			);
			field?.focus();
			// A new number replaces the old one.
			if (field instanceof HTMLInputElement && field.type !== "radio") {
				field.select();
			}
		}
	}, [wanted]);
	return { form, focus: (name: string | undefined) => setWanted(name ? { name } : undefined) };
}
