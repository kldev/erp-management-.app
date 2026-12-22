package erp.sales.adapter.web;

import static erp.shared.adapter.web.ApiDescription.addCodes;
import static erp.shared.adapter.web.ApiDescription.nullableReference;
import static erp.shared.adapter.web.ApiDescription.property;
import static erp.shared.adapter.web.ApiDescription.reference;

import erp.sales.domain.OrderErrors;
import erp.sales.domain.OrderStatus;
import erp.sales.domain.SalesErrors;
import erp.shared.adapter.web.RefusalCodes;
import erp.shared.domain.CountryCode;
import erp.shared.domain.CustomerKind;
import java.util.Arrays;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class SalesApiDescription {

    @Bean
    RefusalCodes salesRefusalCodes() {
        return RefusalCodes.of(SalesErrors.class);
    }

    @Bean
    RefusalCodes orderRefusalCodes() {
        return RefusalCodes.of(OrderErrors.class);
    }

    @Bean
    OpenApiCustomizer describeSales() {
        return api -> {
            addCodes(api, "CountryCode", CountryCode.all());
            addCodes(
                    api,
                    "CustomerKind",
                    Arrays.stream(CustomerKind.values()).map(CustomerKind::code).toList());

            addCodes(
                    api,
                    "OrderStatus",
                    Arrays.stream(OrderStatus.values()).map(OrderStatus::code).toList());
            property(api, "OrderSummaryResponse", "status", reference("OrderStatus"));
            property(api, "OrderResponse", "status", reference("OrderStatus"));
            property(api, "OrderResponse", "invoice", nullableReference("OrderInvoiceResponse"));
            // The list of codes is described by invoicing.
            property(api, "OrderInvoiceResponse", "status", reference("InvoiceStatus"));
            property(api, "OrderLineResponse", "vatCategory", reference("VatCategory"));

            for (var schema : List.of("CreateOrderRequest", "PreviewOrderRequest")) {
                property(api, schema, "currency", reference("Currency"));
            }
            for (var schema : List.of("OrderResponse", "PreviewOrderResponse")) {
                property(api, schema, "exchangeRate", nullableReference("ExchangeRateBody"));
            }

            addCodes(
                    api,
                    "VatNumberStatus",
                    List.of("valid", "invalid", "not_checked", "not_needed"));
            addCodes(api, "VatNumberSource", List.of("vies", "manual"));
            property(api, "CustomerVatNumberResponse", "status", reference("VatNumberStatus"));
            property(
                    api,
                    "CustomerVatNumberResponse",
                    "source",
                    nullableReference("VatNumberSource"));

            property(api, "AddressBody", "country", reference("CountryCode"));
            property(api, "TaxNumberBody", "country", reference("CountryCode"));
            property(
                    api, "CreateOrderRequest", "deliveryAddress", nullableReference("AddressBody"));
            for (var schema :
                    List.of(
                            "CustomerResponse",
                            "CreateCustomerRequest",
                            "ChangeCustomerRequest",
                            "ChangeCustomerDetailsRequest")) {
                property(api, schema, "kind", reference("CustomerKind"));
                property(api, schema, "taxNumber", nullableReference("TaxNumberBody"));
            }
        };
    }
}
