import { createFileRoute } from "@tanstack/react-router";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/products")({
	staticData: { title: "Products", group: "Warehouse", permission: "catalog.read" },
	component: NotReadyPage,
});
