package erp.sales.adapter.config;

import erp.sales.application.Warehouse;
import erp.shared.domain.Address;
import erp.shared.domain.Checks;
import erp.shared.domain.CountryCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class WarehouseConfiguration {

    /** The company has one warehouse and it is in Poland. A wrong address stops the application. */
    @Bean
    Warehouse warehouse(
            @Value("${erp.warehouse-address.street}") String street,
            @Value("${erp.warehouse-address.postal-code}") String postalCode,
            @Value("${erp.warehouse-address.city}") String city) {
        var checks = new Checks();
        var address =
                Address.check(
                        checks,
                        "erp.warehouse-address",
                        new Address.Input(street, postalCode, city, CountryCode.POLAND.value()));
        if (checks.failed()) {
            throw new IllegalStateException("Wrong settings: " + checks.errors());
        }
        return () -> address;
    }
}
