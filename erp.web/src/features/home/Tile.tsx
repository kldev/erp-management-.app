import { Link, type LinkOptions } from "@tanstack/react-router";
import type { ReactNode } from "react";

type Props = { name: string; link: LinkOptions; value: ReactNode; note?: ReactNode };

/** One number with its name. The whole tile is the link. */
export function Tile({ name, link, value, note }: Props) {
	return (
		<Link
			{...link}
			className="grid h-full content-start gap-0.5 rounded-lg border bg-card px-3 py-2.5 sm:px-4 sm:py-3 hover:border-primary"
		>
			<span className="font-medium text-primary">{name}</span>
			<span className="text-xl font-semibold wrap-anywhere">{value}</span>
			{note && <span className="text-sm text-muted-foreground">{note}</span>}
		</Link>
	);
}
