package erp.tax.domain;

import erp.shared.domain.CountryCode;
import erp.shared.domain.VatCategory;
import java.math.BigDecimal;
import java.time.LocalDate;

/** A rate in percent. It is valid until the day before the next one starts. */
public record VatRate(
        CountryCode country, VatCategory category, LocalDate validFrom, BigDecimal rate) {}
