import { createFileRoute } from "@tanstack/react-router";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/invoices_/$invoiceId")({
	staticData: { title: "Invoice", group: "Sales", permission: "invoices.read" },
	component: NotReadyPage,
});
