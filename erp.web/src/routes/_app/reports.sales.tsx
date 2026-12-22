import { createFileRoute } from "@tanstack/react-router";
import { periodOf, periodSearchSchema } from "#/features/reports/period";
import { salesQuery } from "#/features/reports/reportQueries";
import { SalesReportPage } from "#/features/reports/SalesReportPage";
import { loadPage } from "#/features/shell/loadPage";

export const Route = createFileRoute("/_app/reports/sales")({
	staticData: { title: "Sales", group: "Reports", permission: "reports.read" },
	validateSearch: periodSearchSchema,
	loaderDeps: ({ search }) => search,
	loader: ({ context: { queryClient }, deps }) =>
		loadPage(queryClient, "reports.read", () => queryClient.query(salesQuery(periodOf(deps)))),
	component: SalesReportRoute,
});

function SalesReportRoute() {
	const navigate = Route.useNavigate();
	return (
		<SalesReportPage
			period={periodOf(Route.useSearch())}
			onChoose={(period) => navigate({ search: period })}
		/>
	);
}
