import type { ReactNode } from "react";

type Props<T extends string> = {
	label: string;
	value: T | undefined;
	names: Record<T, string>;
	/** The link of one tab. Each list writes its own, so its address and filters are checked. */
	children: (status: T | undefined, tab: ReturnType<typeof tabProps>) => ReactNode;
};

/** Links and not buttons, because each view has its own address. */
export function StatusTabs<T extends string>({ label, value, names, children }: Props<T>) {
	const statuses = [undefined, ...(Object.keys(names) as T[])];
	return (
		<nav aria-label={label} className="overflow-x-auto border-b border-line">
			<ul className="flex min-w-max justify-between sm:justify-start sm:gap-2">
				{statuses.map((status) => (
					<li key={status ?? "all"}>
						{children(status, tabProps(status ? names[status] : "All", status === value))}
					</li>
				))}
			</ul>
		</nav>
	);
}

function tabProps(name: string, current: boolean) {
	return {
		children: name,
		"aria-current": current ? ("page" as const) : undefined,
		// By default "All" would be the current one next to every status.
		activeOptions: { exact: true },
		resetScroll: false,
		className:
			"flex h-11 items-center border-b-3 border-transparent px-1.5 text-muted-foreground transition-colors hover:text-foreground focus-visible:-outline-offset-2 aria-[current=page]:border-primary aria-[current=page]:font-semibold aria-[current=page]:text-primary sm:h-10 sm:px-3",
	};
}
