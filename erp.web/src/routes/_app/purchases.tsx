import { createFileRoute } from "@tanstack/react-router";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/purchases")({
	staticData: { title: "Purchases", group: "Purchasing", permission: "purchases.read" },
	component: NotReadyPage,
});
