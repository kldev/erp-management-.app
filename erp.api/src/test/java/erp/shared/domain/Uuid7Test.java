package erp.shared.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class Uuid7Test {

    @Test
    void hasVersionVariantAndTime() {
        var millis = 1_792_404_900_123L;
        var id = Uuid7.at(millis);

        assertThat(id.version()).isEqualTo(7);
        assertThat(id.variant()).isEqualTo(2);
        assertThat(id.getMostSignificantBits() >>> 16).isEqualTo(millis);
    }

    @Test
    void laterIdSortsAfterEarlier() {
        assertThat(Uuid7.at(1_000).toString()).isLessThan(Uuid7.at(1_001).toString());
    }

    @Test
    void idsFromTheSameMillisecondDiffer() {
        var ids = IntStream.range(0, 10_000).mapToObj(_ -> Uuid7.at(1)).collect(Collectors.toSet());

        assertThat(ids).hasSize(10_000);
    }
}
