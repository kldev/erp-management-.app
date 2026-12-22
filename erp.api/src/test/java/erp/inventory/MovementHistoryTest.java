package erp.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import erp.inventory.MovementHistory.Movement;
import java.util.List;
import org.junit.jupiter.api.Test;

class MovementHistoryTest {

    @Test
    void movementsThatAddUpHaveNoMismatch() {
        assertThat(MovementHistory.firstMismatch(List.of())).isEmpty();
        assertThat(
                        MovementHistory.firstMismatch(
                                List.of(new Movement(100, 100), new Movement(-30, 70))))
                .isEmpty();
    }

    @Test
    void findsTheFirstMovementWhereTheStockWentWrong() {
        var lost = new Movement(-5, 70);

        assertThat(
                        MovementHistory.firstMismatch(
                                List.of(
                                        new Movement(100, 100),
                                        new Movement(-30, 70),
                                        lost,
                                        new Movement(1, 71))))
                .contains(lost);
    }
}
