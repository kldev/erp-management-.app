package erp.purchasing.adapter.web;

import static erp.shared.adapter.web.ApiDescription.addCodes;
import static erp.shared.adapter.web.ApiDescription.nullableReference;
import static erp.shared.adapter.web.ApiDescription.property;
import static erp.shared.adapter.web.ApiDescription.reference;

import erp.purchasing.domain.PurchaseOrderErrors;
import erp.purchasing.domain.PurchaseOrderStatus;
import erp.purchasing.domain.SupplierErrors;
import erp.shared.adapter.web.RefusalCodes;
import java.util.Arrays;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class PurchasingApiDescription {

    @Bean
    RefusalCodes supplierRefusalCodes() {
        return RefusalCodes.of(SupplierErrors.class);
    }

    @Bean
    RefusalCodes purchaseOrderRefusalCodes() {
        return RefusalCodes.of(PurchaseOrderErrors.class);
    }

    @Bean
    OpenApiCustomizer describePurchasing() {
        return api -> {
            addCodes(
                    api,
                    "PurchaseOrderStatus",
                    Arrays.stream(PurchaseOrderStatus.values())
                            .map(PurchaseOrderStatus::code)
                            .toList());
            property(api, "PurchaseSummaryResponse", "status", reference("PurchaseOrderStatus"));
            property(api, "PurchaseResponse", "status", reference("PurchaseOrderStatus"));
            property(
                    api, "PurchaseResponse", "approval", nullableReference("PurchaseMoveResponse"));
            property(api, "PurchaseResponse", "receipt", nullableReference("PurchaseMoveResponse"));
            property(
                    api, "PurchaseResponse", "exchangeRate", nullableReference("ExchangeRateBody"));
            property(api, "PurchaseResponse", "netTotalInPln", nullableReference("MoneyBody"));
            for (var schema :
                    List.of(
                            "CreatePurchaseRequest",
                            "ChangePurchaseRequest",
                            "PreviewPurchaseRequest")) {
                property(api, schema, "currency", reference("Currency"));
            }
            property(api, "PurchaseLineResponse", "vatCategory", reference("VatCategory"));
        };
    }
}
