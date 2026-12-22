import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { Plus } from "lucide-react";
import type { CustomerResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { Section } from "#/components/Section";
import { buttonVariants } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { OrderRows } from "#/features/orders/OrderRows";
import { latestOrdersQuery } from "#/features/orders/orderQueries";

/** The newest orders on the page of a customer. */
export function CustomerOrders({ customer }: { customer: CustomerResponse }) {
	const orders = useQuery(latestOrdersQuery(customer.id));
	const canManage = useCan("orders.manage");
	const search = { customerId: customer.id };
	return (
		<Section title="Latest orders">
			<DataState
				query={orders}
				isEmpty={({ items }) => items.length === 0}
				empty="This customer has no orders yet."
			>
				{({ items }) => (
					<div>
						<OrderRows orders={items} ofOne />
						<Link
							to="/orders"
							search={search}
							className="mt-2.5 inline-block font-semibold text-primary hover:underline"
						>
							All orders of this customer
						</Link>
					</div>
				)}
			</DataState>
			{canManage && customer.active && (
				<Link
					to="/orders/new"
					search={search}
					className={cn(buttonVariants({ variant: "outline" }), "justify-self-start")}
				>
					<Plus aria-hidden />
					New order
				</Link>
			)}
		</Section>
	);
}
