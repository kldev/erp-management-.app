import type { ReactNode } from "react";

/** One value of a card with its name. Belongs in a dl. */
export function DetailRow({ name, children }: { name: string; children: ReactNode }) {
	return (
		<div className="grid gap-x-2 sm:grid-cols-[9rem_1fr]">
			<dt className="text-muted-foreground">{name}</dt>
			<dd className="min-w-0 wrap-anywhere">{children}</dd>
		</div>
	);
}
