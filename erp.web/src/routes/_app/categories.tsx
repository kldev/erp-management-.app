import { createFileRoute } from "@tanstack/react-router";
import { CategoriesPage } from "#/features/catalog/CategoriesPage";
import { categoriesQuery } from "#/features/catalog/catalogQueries";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/categories")({
	staticData: { title: "Categories", group: "Warehouse", permission: "catalog.read" },
	loader: ({ context: { queryClient } }) =>
		loadPage(queryClient, "catalog.read", () => queryClient.query(categoriesQuery)),
	component: CategoriesPage,
});
