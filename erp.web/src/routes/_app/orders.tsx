import { createFileRoute } from "@tanstack/react-router";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/orders")({
	staticData: { title: "Orders", group: "Sales", permission: "orders.read" },
	component: NotReadyPage,
});
