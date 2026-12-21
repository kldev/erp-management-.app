import { type ReactNode, useId } from "react";

/** A part of a page: a heading with a line, without a box. */
export function Section({ title, children }: { title: string; children: ReactNode }) {
	const id = useId();
	return (
		<section aria-labelledby={id} className="min-w-0">
			<h2 id={id} className="border-b border-line pb-1.5 text-base">
				{title}
			</h2>
			<div className="grid gap-4 pt-3.5">{children}</div>
		</section>
	);
}
