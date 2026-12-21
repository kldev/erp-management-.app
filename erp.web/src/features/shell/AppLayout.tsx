import { Dialog } from "@base-ui/react/dialog";
import { Link, type StaticDataRouteOption, useMatches } from "@tanstack/react-router";
import { ChevronLeft, ChevronRight, Menu, PanelLeftClose, PanelLeftOpen, X } from "lucide-react";
import { type ReactNode, useState } from "react";
import { Button } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { NoAccessPage } from "#/features/shell/NoAccessPage";
import { SideMenu } from "#/features/shell/SideMenu";

/** The menu and the path around every page of a signed-in person. */
export function AppLayout({ children }: { children: ReactNode }) {
	const [folded, setFolded] = useState(false);
	const page = useMatches({ select: (matches) => matches.at(-1)?.staticData });
	const allowed = useCan(page?.permission);

	return (
		<div className="min-h-dvh md:flex">
			{/* The first stop of the Tab key, so nobody has to go through the menu on every page. */}
			<a
				href="#content"
				className="fixed top-2 left-2 z-10 -translate-y-20 rounded-md bg-background px-3 py-1.5 font-medium text-primary shadow-dialog focus:translate-y-0"
			>
				Skip to content
			</a>
			<SideMenu
				folded={folded}
				className={`sticky top-0 h-dvh shrink-0 max-md:hidden ${folded ? "w-12" : "w-52"}`}
			/>
			<PhoneBar />
			<div className="min-w-0 flex-1">
				<div className="flex h-11 items-center gap-2 border-b px-2 max-md:hidden">
					<Button
						variant="ghost"
						size="icon"
						aria-label={folded ? "Show menu names" : "Hide menu names"}
						onClick={() => setFolded(!folded)}
					>
						{folded ? <PanelLeftOpen aria-hidden /> : <PanelLeftClose aria-hidden />}
					</Button>
					<nav aria-label="Path" className="min-w-0">
						<ol className="flex items-center gap-1.5 whitespace-nowrap">
							{allowed && page?.group && (
								<li className="flex items-center gap-1.5 text-muted-foreground">
									{page.group}
									<ChevronRight className="size-3.5" aria-hidden />
								</li>
							)}
							{allowed && page?.parent && (
								<li className="flex items-center gap-1.5">
									<Link
										to={page.parent.to}
										activeOptions={{ exact: true }}
										className="font-semibold text-primary hover:underline"
									>
										{page.parent.title}
									</Link>
									<ChevronRight className="size-3.5 text-muted-foreground" aria-hidden />
								</li>
							)}
							<li aria-current="page" className="min-w-0 truncate font-semibold">
								{allowed ? <PageName key={page?.title} page={page} /> : "No access"}
							</li>
						</ol>
					</nav>
				</div>
				{allowed && page?.parent && (
					<nav aria-label="Path" className="border-b md:hidden">
						<Link
							to={page.parent.to}
							activeOptions={{ exact: true }}
							className="flex h-10 items-center gap-1 px-3 font-semibold text-primary"
						>
							<ChevronLeft className="size-4" aria-hidden />
							{page.parent.title}
						</Link>
					</nav>
				)}
				<div id="content" tabIndex={-1} className="outline-none">
					{allowed ? children : <NoAccessPage />}
				</div>
			</div>
		</div>
	);
}

/** A separate component, because each page may bring a hook of its own. */
function PageName({ page }: { page: StaticDataRouteOption | undefined }) {
	const useName = page?.useName ?? noName;
	return useName() ?? page?.title;
}

const noName = () => undefined;

/** On a phone the whole menu slides in from the left. */
function PhoneBar() {
	const [open, setOpen] = useState(false);
	return (
		<header className="flex h-12 items-center gap-1 bg-ink px-1.5 text-ink-foreground md:hidden">
			<Dialog.Root open={open} onOpenChange={setOpen}>
				<Dialog.Trigger
					aria-label="Open menu"
					className="grid size-10 place-items-center rounded-md"
				>
					<Menu className="size-5" aria-hidden />
				</Dialog.Trigger>
				<Dialog.Portal>
					<Dialog.Backdrop className="fixed inset-0 bg-ink/40 md:hidden" />
					<Dialog.Popup className="fixed inset-y-0 left-0 w-68 bg-ink shadow-dialog transition-transform data-ending-style:-translate-x-full data-starting-style:-translate-x-full md:hidden">
						<Dialog.Title className="sr-only">Menu</Dialog.Title>
						<SideMenu className="h-full" onNavigate={() => setOpen(false)} />
						<Dialog.Close
							aria-label="Close menu"
							className="absolute top-1 right-1 grid size-10 place-items-center rounded-md text-ink-foreground"
						>
							<X className="size-5" aria-hidden />
						</Dialog.Close>
					</Dialog.Popup>
				</Dialog.Portal>
			</Dialog.Root>
			<span className="text-lg font-bold">ERP</span>
		</header>
	);
}
