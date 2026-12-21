import type { ReactNode } from "react";

export function Page({ title, children }: { title: string; children: ReactNode }) {
	return (
		<main className="grid gap-4 px-4 py-4.5 md:px-6">
			<h1>{title}</h1>
			{children}
		</main>
	);
}
