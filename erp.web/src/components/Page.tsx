import type { ReactNode } from "react";

type Props = {
	title: string;
	/** Buttons next to the title. */
	actions?: ReactNode;
	children: ReactNode;
};

export function Page({ title, actions, children }: Props) {
	return (
		<main className="grid gap-4 px-4 py-4.5 md:px-6">
			<div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
				<h1>{title}</h1>
				{actions}
			</div>
			{children}
		</main>
	);
}
