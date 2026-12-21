import { createFileRoute } from "@tanstack/react-router";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/suppliers")({
	staticData: { title: "Suppliers", group: "Purchasing", permission: "suppliers.manage" },
	component: NotReadyPage,
});
