package erp.sales.application;

import erp.sales.domain.SalesErrors;
import erp.shared.application.Today;
import erp.shared.application.WriteSession;
import erp.shared.domain.Checks;
import erp.shared.domain.GeneralErrors;
import erp.shared.domain.Result;
import erp.shared.domain.TaxNumber;
import erp.tax.VatNumberCheck;
import erp.tax.VatNumbers;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** What is known today about the EU VAT number of a customer, and a confirmation without VIES. */
@Service
public class CustomerVatNumber {

    public static final int MAX_NOTE = 200;

    /** Only a number of another EU country is checked. Without a result the check is empty. */
    public record State(boolean needed, Optional<VatNumberCheck> check) {}

    private final Customers customers;
    private final VatNumbers vatNumbers;
    private final Today today;
    private final WriteSession writeSession;

    CustomerVatNumber(
            Customers customers, VatNumbers vatNumbers, Today today, WriteSession writeSession) {
        this.customers = customers;
        this.vatNumbers = vatNumbers;
        this.today = today;
        this.writeSession = writeSession;
    }

    public Result<State> find(UUID id) {
        return customers
                .find(id)
                .map(customer ->
                        Result.ok(
                                customer.foreignVatNumber()
                                        .map(number ->
                                                new State(
                                                        true,
                                                        vatNumbers.find(today.date(), number)))
                                        .orElseGet(() -> new State(false, Optional.empty()))))
                .orElseGet(() -> Result.refused(GeneralErrors.NOT_FOUND));
    }

    /** Works like a valid result of today, on the responsibility of the current person. */
    public Result<State> confirm(UUID id, String note, Long version) {
        var checks = new Checks();
        var reason = checks.text("note", note, MAX_NOTE);
        checks.required("version", version);
        if (checks.failed()) {
            return checks.refused();
        }
        var found = customers.find(id);
        if (found.isEmpty()) {
            return Result.refused(GeneralErrors.NOT_FOUND);
        }
        var customer = found.get();
        var foreign = customer.foreignVatNumber();
        if (foreign.isEmpty()) {
            return Result.refused(SalesErrors.VAT_NUMBER_NOT_NEEDED);
        }
        var number = foreign.get();
        var day = today.date();
        var known = vatNumbers.find(day, number);
        if (known.isPresent()) {
            return answer(known.get());
        }
        // Nobody confirms a number that somebody else has just changed.
        if (customer.version() != version) {
            return Result.refused(GeneralErrors.STALE_VERSION);
        }
        return save(day, number, reason);
    }

    /** Reads the result again, because VIES may have answered at the same moment. */
    private Result<State> save(LocalDate day, TaxNumber number, String reason) {
        writeSession.execute(() -> {
            vatNumbers.confirm(day, number, reason);
            return null;
        });
        return answer(vatNumbers.find(day, number).orElseThrow());
    }

    private static Result<State> answer(VatNumberCheck check) {
        return check.valid()
                ? Result.ok(new State(true, Optional.of(check)))
                : Result.refused(SalesErrors.VAT_NUMBER_INVALID);
    }
}
