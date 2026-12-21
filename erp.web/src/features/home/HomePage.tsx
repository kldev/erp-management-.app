import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { KeyRound, LogOut } from "lucide-react";
import { ErrorAlert } from "#/components/ErrorAlert";
import { Button, buttonVariants } from "#/components/ui/button";
import { useMe, useSignOut } from "#/features/auth/authQueries";
import { ROLE_NAMES } from "#/texts/roles";

export function HomePage() {
	const me = useMe();
	const signOut = useSignOut();
	return (
		<main className="grid gap-4 px-4 py-5 md:px-6">
			<header className="flex flex-wrap items-center justify-between gap-3">
				<div>
					<h1>{me.name}</h1>
					<p className="text-muted-foreground">
						{me.roles.map((role) => ROLE_NAMES[role]).join(", ")}
					</p>
				</div>
				<div className="flex flex-wrap gap-2">
					<Link to="/change-password" className={cn(buttonVariants({ variant: "outline" }))}>
						<KeyRound aria-hidden />
						Change password
					</Link>
					<Button variant="outline" disabled={signOut.isPending} onClick={() => signOut.mutate()}>
						<LogOut aria-hidden />
						Sign out
					</Button>
				</div>
			</header>
			{signOut.error && <ErrorAlert error={signOut.error} />}
		</main>
	);
}
