import { Menu } from "@base-ui/react/menu";
import { Link } from "@tanstack/react-router";
import { ChevronsUpDown, CircleUser, KeyRound, LogOut } from "lucide-react";
import { useMe, useSignOut } from "#/features/auth/authQueries";
import { errorText } from "#/texts/refusals";
import { roleNames } from "#/texts/roles";

const ITEM =
	"flex h-10 w-full items-center gap-2.5 px-3.5 outline-none data-highlighted:bg-accent md:h-8.5 [&_svg]:size-4";

export function UserMenu({ folded, onNavigate }: { folded: boolean; onNavigate?: () => void }) {
	const me = useMe();
	const signOut = useSignOut();
	return (
		<div className="border-t border-ink-active">
			{signOut.error && (
				<p role="alert" className="px-4 pt-2 text-xs">
					{errorText(signOut.error)}
				</p>
			)}
			<Menu.Root>
				<Menu.Trigger className="flex w-full items-center gap-2 px-4 py-2 text-left hover:bg-ink-active/60">
					<CircleUser className="size-4 shrink-0" aria-hidden />
					<span className={folded ? "sr-only" : "min-w-0 flex-1 leading-tight"}>
						<span className="block truncate">{me.name}</span>
						<span className="block truncate text-xs text-ink-muted">{roleNames(me.roles)}</span>
						<span className="sr-only">your account</span>
					</span>
					{!folded && <ChevronsUpDown className="size-4 shrink-0" aria-hidden />}
				</Menu.Trigger>
				<Menu.Portal>
					<Menu.Positioner side="top" align="start" sideOffset={6} collisionPadding={8}>
						<Menu.Popup className="max-w-[min(20rem,var(--available-width))] min-w-56 rounded-md border bg-popover pb-1 text-popover-foreground shadow-dialog outline-none">
							<Menu.Group>
								<Menu.GroupLabel className="mb-1 truncate border-b px-3.5 py-2.5">
									{me.email}
								</Menu.GroupLabel>
								<Menu.LinkItem
									closeOnClick
									className={ITEM}
									onClick={onNavigate}
									render={<Link to="/change-password" />}
								>
									<KeyRound aria-hidden />
									Change password
								</Menu.LinkItem>
								<Menu.Item
									className={ITEM}
									disabled={signOut.isPending}
									onClick={() => signOut.mutate()}
								>
									<LogOut aria-hidden />
									Sign out
								</Menu.Item>
							</Menu.Group>
						</Menu.Popup>
					</Menu.Positioner>
				</Menu.Portal>
			</Menu.Root>
		</div>
	);
}
