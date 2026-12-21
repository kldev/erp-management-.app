import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { Lock } from "lucide-react";
import { buttonVariants } from "#/components/ui/button";

export function NoAccessPage() {
	return (
		<main className="grid justify-items-start gap-3 px-4 py-10 md:px-11">
			<Lock className="size-4" aria-hidden />
			<h1>You have no access to this page</h1>
			<p>Your roles do not include it. If you need it for work, ask an administrator.</p>
			<Link to="/" className={cn(buttonVariants({ variant: "outline" }))}>
				Go to the home page
			</Link>
		</main>
	);
}
