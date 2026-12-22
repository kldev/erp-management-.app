package erp.shared.domain;

import java.util.Arrays;
import java.util.Optional;

/** Why an invoice has this VAT rate. */
public enum TaxBasis {
    DOMESTIC("domestic"),
    /** 0% for a company from another EU country, when the goods go to another EU country. */
    INTRA_EU_SUPPLY("intra_eu_supply");

    private final String code;

    TaxBasis(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static Optional<TaxBasis> of(String code) {
        return Arrays.stream(values()).filter(basis -> basis.code.equals(code)).findFirst();
    }
}
