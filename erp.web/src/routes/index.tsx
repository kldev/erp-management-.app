import { createFileRoute } from "@tanstack/react-router";

export const Route = createFileRoute("/")({
	component: HomePage,
});

function HomePage() {
	return (
		<main className="mx-auto max-w-xl px-6 py-24">
			<h1 className="text-4xl">ERP</h1>
		</main>
	);
}
