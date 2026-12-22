package erp.tax.application;

import erp.tax.domain.VatRate;
import java.util.List;

public interface VatRates {

    /** Past, present and future ones. There are only a few for each country. */
    List<VatRate> findAll();
}
