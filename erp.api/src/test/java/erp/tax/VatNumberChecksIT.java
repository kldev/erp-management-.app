package erp.tax;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import erp.shared.application.Actor;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.CountryCode;
import erp.shared.domain.TaxNumber;
import erp.shared.domain.VatNumberStatus;
import erp.tax.application.SavedVatNumberChecks;
import erp.testing.Concurrently;
import erp.testing.DatabaseSupport;
import erp.testing.OutsideServer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/** Its own application, because the address of VIES is read at the start. */
@DirtiesContext
class VatNumberChecksIT extends DatabaseSupport {

    private static final OutsideServer VIES = new OutsideServer();
    private static final Duration ASK_AGAIN_AFTER = Duration.ofMillis(700);

    @Autowired VatNumbers vatNumbers;
    @Autowired SavedVatNumberChecks saved;
    @Autowired WriteSession writeSession;
    @Autowired Today today;

    @DynamicPropertySource
    static void vies(DynamicPropertyRegistry registry) {
        registry.add("erp.vies-url", VIES::url);
        registry.add("erp.vat-numbers.ask-again-after", ASK_AGAIN_AFTER::toString);
    }

    @AfterAll
    static void stopVies() {
        VIES.close();
    }

    @Test
    void theResultCountsOnlyOnItsDayAndIsNotAskedForAgain() {
        VIES.answerTo(Duration.ZERO, VatNumberChecksIT::result);
        var valid = german("100000001");
        var invalid = german("100000006");
        var asked = VIES.requests().size();

        vatNumbers.check(List.of(valid, invalid, valid));
        vatNumbers.check(List.of(valid, invalid));

        assertThat(VIES.requests()).hasSize(asked + 2);
        assertThat(status(valid)).isEqualTo(VatNumberStatus.VALID);
        assertThat(status(invalid)).isEqualTo(VatNumberStatus.INVALID);
        assertThat(vatNumbers.statusOn(today.date().minusDays(1), valid))
                .isEqualTo(VatNumberStatus.NOT_CHECKED);
        assertThat(vatNumbers.statusOn(today.date().plusDays(1), valid))
                .isEqualTo(VatNumberStatus.NOT_CHECKED);
        // The same digits in another country are another number.
        assertThat(status(new TaxNumber(new CountryCode("EE"), "100000001")))
                .isEqualTo(VatNumberStatus.NOT_CHECKED);
    }

    @Test
    void aFailureIsNotAResultAndIsRepeatedAfterAWhile() throws Exception {
        var number = german("200000001");
        VIES.answer(200, "{\"actionSucceed\":false,\"errorWrappers\":[{\"error\":\"TIMEOUT\"}]}");
        vatNumbers.check(List.of(number));
        assertThat(status(number)).isEqualTo(VatNumberStatus.NOT_CHECKED);

        VIES.answerTo(Duration.ZERO, VatNumberChecksIT::result);
        vatNumbers.check(List.of(number));
        assertThat(status(number)).isEqualTo(VatNumberStatus.NOT_CHECKED);

        Thread.sleep(ASK_AGAIN_AFTER);
        vatNumbers.check(List.of(number));
        assertThat(status(number)).isEqualTo(VatNumberStatus.VALID);
    }

    @Test
    void neverAsksAboutMoreThanFiveNumbersAtOnce() {
        var open = new AtomicInteger();
        var mostAtOnce = new AtomicInteger();
        VIES.answerTo(
                Duration.ZERO,
                question -> {
                    mostAtOnce.accumulateAndGet(open.incrementAndGet(), Math::max);
                    sleep(Duration.ofMillis(100));
                    open.decrementAndGet();
                    return result(question);
                });
        var numbers = numbersFrom(500_000_011);

        vatNumbers.check(numbers);

        assertThat(numbers).hasSize(12).allMatch(number -> status(number) == VatNumberStatus.VALID);
        assertThat(mostAtOnce).satisfies(most -> assertThat(most.get()).isBetween(2, 5));
    }

    /** It is the first one, so all the others come after it. */
    @Test
    void aSilentNumberDoesNotStopTheOthers() {
        var silent = german("300000000");
        VIES.answerTo(
                Duration.ZERO,
                question -> {
                    if (question.contains(silent.number())) {
                        sleep(Duration.ofSeconds(6));
                    }
                    return result(question);
                });
        var others = numbersFrom(300_000_011);
        var all = new ArrayList<TaxNumber>();
        all.add(silent);
        all.addAll(others);

        vatNumbers.check(all);

        assertThat(others).allMatch(number -> status(number) == VatNumberStatus.VALID);
        assertThat(status(silent)).isEqualTo(VatNumberStatus.NOT_CHECKED);
    }

    @Test
    void manyInstancesAtOnceSaveOneResult() throws Exception {
        var number = german("400000001");
        Callable<Boolean> save =
                () -> {
                    save(number, true);
                    return true;
                };
        assertThat(Concurrently.run(Collections.nCopies(8, save))).hasSize(8);
        save(number, false);

        assertThat(count()).isEqualTo(1);
        assertThat(status(number)).isEqualTo(VatNumberStatus.VALID);
    }

    @ParameterizedTest
    @CsvSource({
        "vies, true, false, reason",
        "vies, true, true, ",
        "manual, true, false, reason",
        "manual, true, true, ",
        "manual, false, true, reason",
        "manual, true, true, ''",
        "other, true, false, ",
    })
    void theTableRefusesAWrongResult(String source, boolean valid, boolean person, String note) {
        var insert =
                ADMIN.sql(
                                "insert into app.vat_number_checks"
                                        + " (country, number, checked_on, valid, source, confirmed_by, note)"
                                        + " values ('DE', '1', current_date, ?, ?, ?, ?)")
                        .params(valid, source, person ? Actor.SYSTEM.id() : null, note);

        assertThatThrownBy(insert::update).isInstanceOf(DataIntegrityViolationException.class);
    }

    private VatNumberStatus status(TaxNumber number) {
        return vatNumbers.statusOn(today.date(), number);
    }

    private void save(TaxNumber number, boolean valid) {
        Actor.<Boolean, RuntimeException>callAs(
                Actor.SYSTEM,
                () ->
                        writeSession.execute(() -> {
                            saved.save(today.date(), number, valid);
                            return true;
                        }));
    }

    private static int count() {
        return ADMIN.sql("select count(*) from app.vat_number_checks")
                .query(Integer.class)
                .single();
    }

    private static List<TaxNumber> numbersFrom(int first) {
        return IntStream.range(0, 12)
                .mapToObj(i -> german(String.valueOf(first + i * 10)))
                .toList();
    }

    private static TaxNumber german(String number) {
        return new TaxNumber(new CountryCode("DE"), number);
    }

    /** Like the stand-in: a number that ends with 6 is not valid. */
    private static String result(String question) {
        return "{\"countryCode\":\"DE\",\"valid\":%s}".formatted(!question.contains("6\"}"));
    }

    private static void sleep(Duration time) {
        try {
            Thread.sleep(time);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
