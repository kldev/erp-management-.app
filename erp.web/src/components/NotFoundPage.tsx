import { Link } from "@tanstack/react-router";

export function NotFoundPage() {
	return (
		<main className="mx-auto max-w-xl px-6 py-24">
			<h1 className="text-4xl">Page not found</h1>
			<p className="mt-3 text-muted-foreground">
				Check the address or{" "}
				<Link to="/" className="font-medium text-primary underline underline-offset-4">
					start from the home page
				</Link>
				.
			</p>
		</main>
	);
}
