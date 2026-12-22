package erp.invoicing.adapter.web;

import erp.invoicing.domain.InvoiceTotals;
import erp.shared.adapter.web.MoneyBody;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** The same for a preview and for a saved invoice. */
record InvoiceTotalsResponse(
        @Schema(description = "Sum of the net amounts") MoneyBody net,
        @Schema(description = "Sum of the VAT") MoneyBody vat,
        @Schema(description = "Amount to pay") MoneyBody gross,
        @Schema(description = "Sum of the VAT in PLN. Null in PLN and before sending")
                MoneyBody vatInPln,
        @Schema(description = "The same sums for each VAT rate, from the highest one")
                List<VatSumResponse> rates) {

    record VatSumResponse(
            @Schema(description = "Percent with two decimal places", example = "23.00")
                    String vatRate,
            @Schema(description = "Country whose VAT it is") String vatCountry,
            @Schema(description = "Why this rate") String taxBasis,
            @Schema(description = "Net amount of the lines with this rate") MoneyBody net,
            @Schema(description = "VAT of these lines") MoneyBody vat,
            @Schema(description = "Gross amount of these lines") MoneyBody gross,
            @Schema(description = "VAT of these lines in PLN. Null in PLN and before sending")
                    MoneyBody vatInPln) {

        static VatSumResponse of(InvoiceTotals.OfRate sum) {
            return new VatSumResponse(
                    sum.tax().rate().toPlainString(),
                    sum.tax().country().value(),
                    sum.tax().basis().code(),
                    MoneyBody.of(sum.net()),
                    MoneyBody.of(sum.vat()),
                    MoneyBody.of(sum.gross()),
                    MoneyBody.ofNullable(sum.vatInPln()));
        }
    }

    static InvoiceTotalsResponse of(InvoiceTotals totals) {
        return new InvoiceTotalsResponse(
                MoneyBody.of(totals.net()),
                MoneyBody.of(totals.vat()),
                MoneyBody.of(totals.gross()),
                MoneyBody.ofNullable(totals.vatInPln()),
                totals.rates().stream().map(VatSumResponse::of).toList());
    }
}
