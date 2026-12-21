import type { ReactNode } from "react";

/** A dense table with lines only between rows. On a phone the screen shows cards instead. */
export function Table({
	label,
	head,
	children,
}: {
	label: string;
	head: string[];
	children: ReactNode;
}) {
	return (
		<table
			aria-label={label}
			className="w-full border-t border-line max-md:hidden [&_td]:h-8 [&_td]:border-b [&_td]:px-2.5 [&_td]:py-1"
		>
			<thead>
				<tr>
					{head.map((name) => (
						<th
							key={name}
							scope="col"
							className="h-8 border-b border-line px-2.5 text-left text-xs font-semibold text-muted-foreground"
						>
							{name}
						</th>
					))}
				</tr>
			</thead>
			<tbody>{children}</tbody>
		</table>
	);
}
