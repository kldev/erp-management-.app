import type { ReactNode } from "react";
import warehouse from "#/assets/warehouse.webp";

/** Pages before the application itself: a picture and one form. */
export function AuthLayout({ children }: { children: ReactNode }) {
	return (
		<div className="grid min-h-dvh grid-rows-[12rem_1fr] md:grid-cols-[1.15fr_minmax(26rem,1fr)] md:grid-rows-1">
			<header className="relative flex flex-col justify-between overflow-hidden bg-ink p-4 text-white md:px-9 md:py-7">
				<img
					src={warehouse}
					alt=""
					className="absolute inset-0 size-full object-cover object-[50%_82%] md:object-[50%_62%]"
				/>
				<div className="absolute inset-0 bg-linear-to-b from-ink/75 via-ink/20 via-45% to-ink/90" />
				<span className="relative text-2xl font-bold">ERP</span>
				<p className="relative max-w-[19ch] text-xl leading-tight font-semibold md:text-4xl">
					Every order, from the shelf to the invoice.
				</p>
			</header>
			<main className="mx-auto grid w-full max-w-106 content-start gap-5 px-4 py-6 md:content-center md:px-6">
				{children}
			</main>
		</div>
	);
}
