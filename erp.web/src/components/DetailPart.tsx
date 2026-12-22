import type { ReactNode } from "react";

/** Values of a card that change together, with their button. On a phone it is below the data. */
export function DetailPart({ action, children }: { action: ReactNode; children: ReactNode }) {
	return (
		<div className="grid gap-2 py-2.5 sm:flex sm:items-start sm:justify-between">
			<dl className="grid min-w-0 gap-2">{children}</dl>
			{action}
		</div>
	);
}
