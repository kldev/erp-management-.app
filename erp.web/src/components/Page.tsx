import { cn } from "cn";
import type { ReactNode } from "react";

type Props = {
	title: string;
	/** Next to the title, e.g. a status. */
	beside?: ReactNode;
	/** Buttons next to the title. */
	actions?: ReactNode;
	/** For tables with few columns. On a very wide screen the ends of a row would be too far apart. */
	narrow?: boolean;
	children: ReactNode;
};

export function Page({ title, beside, actions, narrow, children }: Props) {
	return (
		<main className={cn("grid gap-4 px-4 py-4.5 md:px-6", narrow && "max-w-7xl")}>
			<div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-2">
				<div className="flex min-w-0 flex-wrap items-center gap-x-3.5 gap-y-1">
					<h1 className="wrap-anywhere">{title}</h1>
					{beside}
				</div>
				{actions}
			</div>
			{children}
		</main>
	);
}
