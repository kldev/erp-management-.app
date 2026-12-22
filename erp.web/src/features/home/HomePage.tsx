import { Link } from "@tanstack/react-router";
import { Page } from "#/components/Page";
import { useMe } from "#/features/auth/authQueries";
import { Dashboard } from "#/features/home/Dashboard";
import { useMenu } from "#/features/shell/useMenu";
import { roleNames } from "#/texts/roles";

export function HomePage() {
	const me = useMe();
	const groups = useMenu().filter(({ name }) => name);
	return (
		<Page title={me.name}>
			<p className="text-muted-foreground">{roleNames(me.roles)}</p>
			{groups.length === 0 && <p>There are no screens for your roles yet.</p>}
			<Dashboard />
			<div className="grid gap-6 pt-2 sm:grid-cols-2 lg:grid-cols-4">
				{groups.map(({ name, pages }) => (
					<section key={name}>
						<h2 className="border-b border-line pb-1.5 text-base">{name}</h2>
						<ul>
							{pages.map(({ to, title, icon: Icon }) => (
								<li key={to} className="border-b">
									<Link
										to={to}
										className="flex h-10 items-center gap-2.5 font-medium text-primary hover:underline"
									>
										<Icon className="size-4" aria-hidden />
										{title}
									</Link>
								</li>
							))}
						</ul>
					</section>
				))}
			</div>
		</Page>
	);
}
