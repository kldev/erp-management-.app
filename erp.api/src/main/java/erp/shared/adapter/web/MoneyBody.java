package erp.shared.adapter.web;

import erp.shared.domain.Money;
import io.swagger.v3.oas.annotations.media.Schema;

/** An amount in requests and responses. A text, because JavaScript would count it in binary. */
public record MoneyBody(
        @Schema(
                        description = "Digits with a dot and at most two decimal places",
                        example = "129.99")
                String amount,
        @Schema(description = "Currency of the amount") String currency) {

    public static MoneyBody of(Money money) {
        return new MoneyBody(money.amount().toPlainString(), money.currency().name());
    }

    public static MoneyBody ofNullable(Money money) {
        return money == null ? null : of(money);
    }

    /** The whole object may be missing in a request. */
    public static Money.Input toInput(MoneyBody body) {
        return body == null ? null : new Money.Input(body.amount(), body.currency());
    }
}
