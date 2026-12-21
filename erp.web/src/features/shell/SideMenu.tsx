import { Tooltip } from "@base-ui/react/tooltip";
import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { UserMenu } from "#/features/shell/UserMenu";
import { type MenuPage, useMenu } from "#/features/shell/useMenu";

type Props = { folded?: boolean; className?: string; onNavigate?: () => void };

export function SideMenu({ folded = false, className, onNavigate }: Props) {
	const groups = useMenu();
	return (
		<div className={cn("flex flex-col bg-ink text-ink-foreground", className)}>
			<nav aria-label="Main" className="min-h-0 flex-1 overflow-y-auto pb-4">
				<Link
					to="/"
					onClick={onNavigate}
					className={cn(
						"flex h-11 items-center font-bold",
						folded ? "justify-center" : "px-4 text-lg",
					)}
				>
					ERP
				</Link>
				<Tooltip.Provider delay={200}>
					{groups.map(({ name, pages }) => (
						<div key={name ?? ""}>
							{name && (
								<h2
									className={
										folded
											? "mx-2.5 my-2 h-px overflow-hidden bg-ink-active text-transparent"
											: "px-4 pt-3.5 pb-1 text-xs text-ink-muted"
									}
								>
									{name}
								</h2>
							)}
							<ul>
								{pages.map((page) => (
									<li key={page.to}>
										<MenuLink page={page} folded={folded} onNavigate={onNavigate} />
									</li>
								))}
							</ul>
						</div>
					))}
				</Tooltip.Provider>
			</nav>
			<UserMenu folded={folded} onNavigate={onNavigate} />
		</div>
	);
}

type MenuLinkProps = { page: MenuPage; folded: boolean; onNavigate?: () => void };

function MenuLink({ page: { to, title, icon: Icon }, folded, onNavigate }: MenuLinkProps) {
	const link = (
		<Link
			to={to}
			activeOptions={{ exact: to === "/", includeSearch: false }}
			onClick={onNavigate}
			className="group flex h-10 items-center gap-2.5 border-l-3 border-transparent pr-4 pl-3.25 hover:bg-ink-active/60 aria-[current=page]:border-signal aria-[current=page]:bg-ink-active aria-[current=page]:font-semibold md:h-8"
		>
			<Icon
				className="size-4 shrink-0 text-ink-muted group-aria-[current=page]:text-inherit"
				aria-hidden
			/>
			<span className={folded ? "sr-only" : undefined}>{title}</span>
		</Link>
	);
	if (!folded) {
		return link;
	}
	return (
		<Tooltip.Root>
			<Tooltip.Trigger render={link} />
			<Tooltip.Portal>
				<Tooltip.Positioner side="right" sideOffset={6}>
					<Tooltip.Popup className="rounded-md bg-foreground px-2 py-1 text-xs text-background">
						{title}
					</Tooltip.Popup>
				</Tooltip.Positioner>
			</Tooltip.Portal>
		</Tooltip.Root>
	);
}
