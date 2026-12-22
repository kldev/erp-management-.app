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
		<nav
			aria-label={label}
			className="overflow-x-auto border-b border-line"
			onFocus={({ target, currentTarget }) => {
				// The browser leaves a tab that is partly in sight. Under a mouse nothing may move before the click.
				if (target.matches(":focus-visible")) {
					center(target, currentTarget);
				}
			}}
		>
			<ul className="flex min-w-max justify-between sm:justify-start sm:gap-2">
				{statuses.map((status) => (
					<li key={status ?? "all"} ref={status === value ? keepInView : undefined}>
						{children(status, tabProps(status ? names[status] : "All", status === value))}
					</li>
				))}
			</ul>
		</nav>
	);
}

/** On a phone the tabs may not fit. Called at the start, for each new choice, and again when the phone is turned. */
function keepInView(tab: HTMLLIElement) {
	const row = tab.closest("nav");
	if (!row) {
		return;
	}
	const observer = new ResizeObserver(() => center(tab, row));
	observer.observe(row);
	return () => observer.disconnect();
}

/** Scrolls only the row, never the page. In the middle, so the neighbours show that there is more. */
function center(tab: Element, row: Element) {
	const { left, width } = tab.getBoundingClientRect();
	const { left: rowLeft, width: rowWidth } = row.getBoundingClientRect();
	row.scrollLeft += left + width / 2 - (rowLeft + rowWidth / 2);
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
