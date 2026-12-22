package erp.invoicing.adapter.web;

import static erp.shared.adapter.web.ApiDescription.addCodes;
import static erp.shared.adapter.web.ApiDescription.property;
import static erp.shared.adapter.web.ApiDescription.reference;

import erp.invoicing.domain.InvoiceErrors;
import erp.shared.adapter.web.RefusalCodes;
import erp.shared.domain.TaxBasis;
import java.util.Arrays;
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
            property(api, "InvoiceLineRequest", "vatCategory", reference("VatCategory"));
            property(api, "VatSumResponse", "vatCountry", reference("CountryCode"));
            property(api, "VatSumResponse", "taxBasis", reference("TaxBasis"));
        };
    }
}
