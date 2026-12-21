import { createFileRoute } from "@tanstack/react-router";
import { NotReadyPage } from "#/features/shell/NotReadyPage";

export const Route = createFileRoute("/_app/accounts")({
	staticData: { title: "Accounts", group: "Administration", permission: "accounts.manage" },
	component: NotReadyPage,
});
