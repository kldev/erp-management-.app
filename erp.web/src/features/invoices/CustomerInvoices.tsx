import { useQuery } from "@tanstack/react-query";
import { Link } from "@tanstack/react-router";
import { cn } from "cn";
import { Plus } from "lucide-react";
import type { CustomerResponse } from "#/api/generated/models";
import { DataState } from "#/components/DataState";
import { Section } from "#/components/Section";
import { buttonVariants } from "#/components/ui/button";
import { useCan } from "#/features/auth/authQueries";
import { InvoiceRows } from "#/features/invoices/InvoiceRows";
import { latestInvoicesQuery } from "#/features/invoices/invoiceQueries";

/** The newest invoices on the page of a customer. */
export function CustomerInvoices({ customer }: { customer: CustomerResponse }) {
	const invoices = useQuery(latestInvoicesQuery(customer.id));
	const canManage = useCan("invoices.manage");
	const search = { customerId: customer.id };
	return (
		<Section title="Latest invoices">
			<DataState
				query={invoices}
				isEmpty={({ items }) => items.length === 0}
				empty="This customer has no invoices yet."
			>
				{({ items }) => (
					<div>
						<InvoiceRows invoices={items} ofOne />
						<Link
							to="/invoices"
							search={search}
							className="mt-2.5 inline-block font-semibold text-primary hover:underline"
						>
							All invoices of this customer
						</Link>
					</div>
				)}
			</DataState>
			{canManage && customer.active && (
				<Link
					to="/invoices/new"
					search={search}
					className={cn(buttonVariants({ variant: "outline" }), "justify-self-start")}
				>
					<Plus aria-hidden />
					New invoice
				</Link>
			)}
		</Section>
	);
}
