package erp.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** The procedures do not check formats, and the API would refuse to save a wrong customer again. */
class CustomersSeedTest {

    private static final Map<String, String> FORMATS =
            Map.of("PL", "000[0-9]{7}", "DE", "000[0-9]{6}", "BE", "000[0-9]{7}");
    private static final int[] WEIGHTS = {6, 5, 7, 2, 3, 4, 5, 6, 7};

    @Test
    void taxNumbersHaveACorrectFormat() {
        for (var customer : CustomersSeed.CUSTOMERS) {
            if (customer.taxNumber() == null) {
                continue;
            }
            assertThat(customer.taxNumber())
                    .as(customer.name())
                    .matches(FORMATS.get(customer.taxCountry()));
            if (customer.taxCountry().equals("PL")) {
                assertThat(checkDigit(customer.taxNumber()))
                        .as(customer.name())
                        .isEqualTo(customer.taxNumber().charAt(9) - '0');
            }
        }
    }

    @Test
    void contactsAndPostalCodesHaveACorrectFormat() {
        assertThat(CustomersSeed.CUSTOMERS)
                .allSatisfy(customer -> {
                    assertThat(customer.email()).matches("|[a-z.]+@([a-z]+\\.)?example\\.com");
                    assertThat(customer.phone()).matches("[0-9 +]{0,30}");
                    assertThat(customer.postalCode())
                            .matches(
                                    customer.country().equals("PL")
                                            ? "[0-9]{2}-[0-9]{3}"
                                            : "[0-9]+");
                });
    }

    private static int checkDigit(String number) {
        var sum = 0;
        for (var i = 0; i < WEIGHTS.length; i++) {
            sum += WEIGHTS[i] * (number.charAt(i) - '0');
        }
        return sum % 11;
    }
}
