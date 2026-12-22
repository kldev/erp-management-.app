import { useRouter } from "@tanstack/react-router";
import {
	Boxes,
	Building2,
	ChartNoAxesColumn,
	ClipboardList,
	HandCoins,
	House,
	Package,
	ReceiptText,
	ShoppingCart,
	Tags,
	UserCog,
	Users,
} from "lucide-react";
import { useMe } from "#/features/auth/authQueries";

const PAGES = [
	{ to: "/", icon: House },
	{ to: "/orders", icon: ClipboardList },
	{ to: "/customers", icon: Users },
	{ to: "/invoices", icon: ReceiptText },
	{ to: "/purchases", icon: ShoppingCart },
	{ to: "/suppliers", icon: Building2 },
	{ to: "/products", icon: Package },
	{ to: "/categories", icon: Tags },
	{ to: "/reports/sales", icon: ChartNoAxesColumn },
	{ to: "/reports/stock-value", icon: Boxes },
	{ to: "/reports/receivables", icon: HandCoins },
	{ to: "/accounts", icon: UserCog },
] as const;

export type MenuPage = (typeof PAGES)[number] & { title: string };
export type MenuGroup = { name: string | undefined; pages: MenuPage[] };

/** Pages this person may open, in groups. A group without pages is left out. */
export function useMenu(): MenuGroup[] {
	const { permissions } = useMe();
	const { routesByPath } = useRouter();
	const groups: MenuGroup[] = [];
	for (const page of PAGES) {
		const { title = page.to, group, permission } = routesByPath[page.to].options.staticData ?? {};
		if (permission && !permissions.includes(permission)) {
			continue;
		}
		let last = groups.at(-1);
		if (last?.name !== group || !last) {
			last = { name: group, pages: [] };
			groups.push(last);
		}
		last.pages.push({ ...page, title });
	}
	return groups;
}
