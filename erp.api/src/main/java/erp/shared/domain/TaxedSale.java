package erp.shared.domain;

/**
 * What decides about the VAT of a sale besides the goods and the day. A person has no tax number,
 * and then its country is null.
 */
public record TaxedSale(
        CountryCode deliveryCountry,
        CustomerKind buyer,
        CountryCode taxNumberCountry,
        VatNumberStatus vatNumber) {

    /** The Polish VAT for everybody, so nothing about the buyer matters. */
    public static TaxedSale inPoland() {
        return new TaxedSale(CountryCode.POLAND, null, null, VatNumberStatus.NOT_CHECKED);
    }

    /**
     * Whether the rate depends on the VAT number. The number may come from another country than the
     * one where the goods go.
     */
    public boolean needsVatNumber() {
        return deliveryCountry.isInEuAbroad()
                && buyer == CustomerKind.COMPANY
                && taxNumberCountry.isInEuAbroad();
    }
}
