package erp.invoicing.adapter.web;

import static erp.shared.adapter.web.ApiDescription.addCodes;
import static erp.shared.adapter.web.ApiDescription.nullableReference;
import static erp.shared.adapter.web.ApiDescription.property;
import static erp.shared.adapter.web.ApiDescription.reference;

import erp.invoicing.domain.EvidenceKind;
import erp.invoicing.domain.InvoiceErrors;
import erp.invoicing.domain.InvoiceStatus;
import erp.shared.adapter.web.RefusalCodes;
import erp.shared.domain.TaxBasis;
import java.util.Arrays;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class InvoicingApiDescription {

    @Bean
    RefusalCodes invoiceRefusalCodes() {
        return RefusalCodes.of(InvoiceErrors.class);
    }

    @Bean
    OpenApiCustomizer describeInvoicing() {
        return api -> {
            addCodes(
                    api, "TaxBasis", Arrays.stream(TaxBasis.values()).map(TaxBasis::code).toList());
            addCodes(
                    api,
                    "InvoiceStatus",
                    Arrays.stream(InvoiceStatus.values()).map(InvoiceStatus::code).toList());
            for (var schema : List.of("InvoiceSummaryResponse", "InvoiceResponse")) {
                property(api, schema, "status", reference("InvoiceStatus"));
                property(api, schema, "order", nullableReference("InvoiceOrderResponse"));
            }
            for (var schema :
                    List.of(
                            "CreateInvoiceRequest",
                            "ChangeInvoiceRequest",
                            "PreviewInvoiceRequest")) {
                property(api, schema, "currency", reference("Currency"));
            }
            for (var schema :
                    List.of("InvoiceLineResponse", "VatSumResponse", "InvoiceTotalsResponse")) {
                property(api, schema, "vatInPln", nullableReference("MoneyBody"));
            }
            property(api, "InvoiceResponse", "exchangeRate", nullableReference("ExchangeRateBody"));
            property(
                    api,
                    "InvoiceResponse",
                    "vatNumberCheck",
                    nullableReference("InvoiceVatNumberResponse"));
            property(
                    api,
                    "InvoiceResponse",
                    "expectedTotals",
                    nullableReference("InvoiceTotalsResponse"));
            property(api, "InvoiceResponse", "deliveryCountry", reference("CountryCode"));
            // The lists of codes are described by sales.
            property(api, "InvoiceVatNumberResponse", "status", reference("VatNumberStatus"));
            property(
                    api,
                    "InvoiceVatNumberResponse",
                    "source",
                    nullableReference("VatNumberSource"));
            addCodes(
                    api,
                    "EvidenceKind",
                    Arrays.stream(EvidenceKind.values()).map(EvidenceKind::code).toList());
            property(api, "ExportEvidenceResponse", "kind", reference("EvidenceKind"));
            property(api, "AddEvidenceRequest", "kind", reference("EvidenceKind"));
            property(api, "BuyerResponse", "kind", reference("CustomerKind"));
            property(api, "BuyerResponse", "taxNumber", nullableReference("TaxNumberBody"));
            property(api, "InvoiceLineResponse", "vatCategory", reference("VatCategory"));
            property(api, "InvoiceLineRequest", "vatCategory", reference("VatCategory"));
            property(api, "VatSumResponse", "vatCountry", reference("CountryCode"));
            property(api, "VatSumResponse", "taxBasis", reference("TaxBasis"));
        };
    }
}
