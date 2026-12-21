import { createFileRoute } from "@tanstack/react-router";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/customers")({
	staticData: { title: "Customers", group: "Sales", permission: "customers.read" },
	component: NotReadyPage,
});
