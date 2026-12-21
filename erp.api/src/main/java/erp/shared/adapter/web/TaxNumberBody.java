package erp.shared.adapter.web;

import erp.shared.domain.TaxNumber;
import io.swagger.v3.oas.annotations.media.Schema;

/** A tax number in requests and responses. */
public record TaxNumberBody(
        @Schema(description = "Country that gave the number") String country,
        @Schema(
                        description =
                                "Saved without spaces, dashes, dots and the prefix of an EU country",
                        example = "1234563218")
                String number) {

    /** Null when there is no number. */
    public static TaxNumberBody of(TaxNumber taxNumber) {
        return taxNumber == null
                ? null
                : new TaxNumberBody(taxNumber.country().value(), taxNumber.number());
    }

    /** The whole object may be missing in a request. */
    public static TaxNumber.Input toInput(TaxNumberBody body) {
        return body == null ? null : new TaxNumber.Input(body.country(), body.number());
    }
}
