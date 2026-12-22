package erp.seed;

import static org.assertj.core.api.Assertions.assertThat;

import erp.seed.PurchasesSeed.Status;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** The procedures save what they get, so wrong sample data would stay in the database. */
class PurchasesSeedTest {

    private static final BigDecimal LARGE = new BigDecimal("10000.00");

    @Test
    void amountsAreCountedAsInTheApi() {
        for (var purchase : PurchasesSeed.PURCHASES) {
            for (var line : purchase.lines()) {
                assertThat(line.net())
                        .as("%s from %s", line.product().sku(), purchase.supplier().name())
                        .isEqualTo(line.unitCost().multiply(BigDecimal.valueOf(line.quantity())));
            }
        }
    }

    @Test
    void purchasesFollowTheRulesOfTheApi() {
        assertThat(PurchasesSeed.PURCHASES)
                .allSatisfy(purchase -> {
                    assertThat(purchase.supplier().active()).isTrue();
                    assertThat(purchase.lines())
                            .extracting(line -> line.product().id())
                            .doesNotHaveDuplicates();
                    assertThat(purchase.lines()).allMatch(line -> line.product().active());
                    var approved =
                            purchase.status() == Status.APPROVED
                                    || purchase.status() == Status.RECEIVED;
                    assertThat(purchase.approver() != null).isEqualTo(approved);
                    if (approved && purchase.netTotal().compareTo(LARGE) >= 0) {
                        assertThat(purchase.approver()).isNotEqualTo(purchase.author());
                    }
                });
    }

    @Test
    void thereIsAPurchaseInEveryStatus() {
        assertThat(PurchasesSeed.PURCHASES)
                .extracting(PurchasesSeed.Purchase::status)
                .contains(Status.values());
    }
}
