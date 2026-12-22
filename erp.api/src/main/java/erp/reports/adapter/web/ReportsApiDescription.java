package erp.reports.adapter.web;

import static erp.shared.adapter.web.ApiDescription.nullableReference;
import static erp.shared.adapter.web.ApiDescription.property;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which objects may be null. */
@Configuration
class ReportsApiDescription {

    @Bean
    OpenApiCustomizer describeReports() {
        return api -> {
            property(
                    api,
                    "DashboardResponse",
                    "overdueInvoices",
                    nullableReference("OverdueInvoicesResponse"));
            property(api, "DashboardResponse", "salesThisMonth", nullableReference("MoneyBody"));
        };
    }
}
