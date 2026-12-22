package erp.reports.domain;

import static java.util.stream.Collectors.collectingAndThen;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.reducing;
import static java.util.stream.Collectors.toList;

import erp.shared.domain.Currency;
import erp.shared.domain.Money;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collector;

/** What customers have to pay, by the time since the due date. */
public record Receivables(LocalDate day, Amounts total, List<Customer> customers) {

    private static final Money ZERO = Money.zero(Currency.PLN);

    /** What one customer has to pay on one day, from all invoices together. */
    public record Due(UUID customerId, String customerName, LocalDate date, Money amount) {}

    public record Customer(UUID id, String name, Amounts amounts) {}

    public record Amounts(Map<Overdue, Money> byOverdue) {

        static Amounts of(LocalDate day, List<Due> dues) {
            return new Amounts(
                    dues.stream()
                            .collect(
                                    groupingBy(
                                            due -> Overdue.on(day, due.date()),
                                            reducing(ZERO, Due::amount, Money::plus))));
        }

        public Money in(Overdue overdue) {
            return byOverdue.getOrDefault(overdue, ZERO);
        }

        public Money total() {
            return byOverdue.values().stream().reduce(ZERO, Money::plus);
        }

        private BigDecimal afterDueDate() {
            return total().amount().subtract(in(Overdue.NOT_YET).amount());
        }
    }

    /**
     * From the customer who is late with the largest amount, then from the largest one. Equal ones
     * stay in the order in which they came.
     */
    public static Receivables of(LocalDate day, List<Due> dues) {
        var customers =
                dues.stream()
                        .collect(groupingBy(Due::customerId, LinkedHashMap::new, toCustomer(day)))
                        .values()
                        .stream()
                        .sorted(
                                Comparator.comparing((Customer customer) ->
                                                customer.amounts().afterDueDate())
                                        .thenComparing(
                                                customer -> customer.amounts().total().amount())
                                        .reversed())
                        .toList();
        return new Receivables(day, Amounts.of(day, dues), customers);
    }

    private static Collector<Due, ?, Customer> toCustomer(LocalDate day) {
        return collectingAndThen(
                toList(),
                dues ->
                        new Customer(
                                dues.getFirst().customerId(),
                                dues.getFirst().customerName(),
                                Amounts.of(day, dues)));
    }
}
