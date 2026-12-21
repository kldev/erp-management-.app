package erp.catalog.adapter.web;

import static erp.shared.adapter.web.ApiDescription.addCodes;
import static erp.shared.adapter.web.ApiDescription.property;
import static erp.shared.adapter.web.ApiDescription.reference;

import erp.catalog.domain.CatalogErrors;
import erp.shared.adapter.web.RefusalCodes;
import erp.shared.domain.Currency;
import erp.shared.domain.VatCategory;
import java.util.Arrays;
import java.util.List;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Adds what the description cannot learn from types: which texts are codes. */
@Configuration
class CatalogApiDescription {

    @Bean
    RefusalCodes catalogRefusalCodes() {
        return RefusalCodes.of(CatalogErrors.class);
    }

    @Bean
    OpenApiCustomizer describeCatalog() {
        return api -> {
            addCodes(api, "Currency", Arrays.stream(Currency.values()).map(Enum::name).toList());
            addCodes(
                    api,
                    "VatCategory",
                    Arrays.stream(VatCategory.values()).map(VatCategory::code).toList());

            property(api, "MoneyBody", "currency", reference("Currency"));
            for (var schema :
                    List.of("ProductResponse", "CreateProductRequest", "ChangeProductRequest")) {
                property(api, schema, "vatCategory", reference("VatCategory"));
            }
        };
    }
}
