package erp.seed;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The procedures do not check formats, and the API would refuse to save a wrong supplier again. */
class SuppliersSeedTest {

    @Test
    void theDataHasACorrectFormat() {
        assertThat(SuppliersSeed.SUPPLIERS)
                .allSatisfy(supplier -> {
                    var polish = supplier.country().equals("PL");
                    assertThat(supplier.taxNumber())
                            .matches(polish ? "000[0-9]{7}" : "000[0-9]{6}");
                    if (polish) {
                        assertThat(CustomersSeedTest.checkDigit(supplier.taxNumber()))
                                .isEqualTo(supplier.taxNumber().charAt(9) - '0');
                    }
                    assertThat(supplier.email()).matches("|[a-z]+@[a-z]+\\.example\\.com");
                    assertThat(supplier.phone()).matches("[0-9 +]{0,30}");
                    assertThat(supplier.postalCode())
                            .matches(polish ? "[0-9]{2}-[0-9]{3}" : "[0-9]{5}");
                });
    }
}
