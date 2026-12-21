import { createFileRoute, notFound } from "@tanstack/react-router";
import { NotFoundPage } from "#/components/NotFoundPage";

/** An unknown address, also only for signed-in people. */
export const Route = createFileRoute("/_app/$")({
	staticData: { title: "Page not found" },
	loader: () => {
		throw notFound();
	},
	notFoundComponent: NotFoundPage,
});
