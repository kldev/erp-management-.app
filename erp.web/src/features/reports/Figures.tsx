import type { ReactNode } from "react";

/** The main numbers of a report, each under its name. As many next to each other as fit. */
export function Figures({ items }: { items: { name: string; value: ReactNode }[] }) {
	return (
		<dl className="grid grid-cols-[repeat(auto-fit,minmax(9rem,1fr))] gap-x-6 gap-y-3 border-y border-line py-3">
			{items.map(({ name, value }) => (
				<div key={name} className="min-w-0">
					<dt className="text-xs text-muted-foreground">{name}</dt>
					<dd className="text-base font-semibold wrap-anywhere">{value}</dd>
				</div>
			))}
		</dl>
	);
}
