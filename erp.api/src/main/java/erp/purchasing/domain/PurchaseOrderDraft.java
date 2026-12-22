package erp.purchasing.domain;

import erp.shared.domain.Checks;
import erp.shared.domain.Currency;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Checked content of a purchase, before anybody looked whether the supplier and products exist. The
 * currency is the one of the costs, the same in all lines.
 */
public record PurchaseOrderDraft(UUID supplierId, List<PurchaseOrderLineDraft> lines) {

    /** As it came in a request. */
    public record Input(
            UUID supplierId, String currency, List<PurchaseOrderLineDraft.Input> lines) {}

    public PurchaseOrderDraft {
        lines = List.copyOf(lines);
    }

    /** The result is valid only when no check failed. */
    public static PurchaseOrderDraft check(Checks checks, Input input) {
        checks.required("supplierId", input.supplierId());
        var currency = Currency.check(checks, "currency", input.currency());
        return new PurchaseOrderDraft(
                input.supplierId(), PurchaseOrderLineDraft.check(checks, currency, input.lines()));
    }

    /**
     * Recognizes a repeated request. A draft may change later, so its current content says nothing
     * about the first request. Changing this text would break the keys already saved.
     */
    public String digest() {
        var text = new StringBuilder().append(supplierId);
        for (var line : lines) {
            text.append('\n')
                    .append(line.productId())
                    .append(' ')
                    .append(line.quantity())
                    .append(' ')
                    .append(line.unitCost().amount().toPlainString())
                    .append(' ')
                    .append(line.unitCost().currency());
        }
        try {
            var sha256 = MessageDigest.getInstance("SHA-256");
            return HexFormat.of()
                    .formatHex(sha256.digest(text.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }
}
