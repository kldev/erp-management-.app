package erp.probe.domain;

import erp.shared.domain.Refusal;
import erp.shared.domain.RefusalKind;

public final class ProbeErrors {

    public static final Refusal NOT_DRAFT = Refusal.of("probe.not_draft", RefusalKind.CONFLICT);
    public static final Refusal NUMBER_TAKEN =
            Refusal.of("probe.number_taken", RefusalKind.CONFLICT);
    public static final Refusal NOT_ENOUGH = Refusal.of("probe.not_enough", RefusalKind.CONFLICT);

    private ProbeErrors() {}
}
