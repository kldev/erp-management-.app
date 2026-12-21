import { useRouter } from "@tanstack/react-router";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Button } from "#/components/ui/button";

/** A page that could not be loaded. Never a blank one. */
export function FailurePage({ error }: { error: unknown }) {
	const router = useRouter();
	return (
		<main className="mx-auto grid max-w-xl gap-4 px-6 py-24">
			<h1>This page could not be loaded</h1>
			<ErrorAlert error={error}>
				<Button variant="outline" className="text-foreground" onClick={() => router.invalidate()}>
					Try again
				</Button>
			</ErrorAlert>
		</main>
	);
}
