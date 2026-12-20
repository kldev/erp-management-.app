package erp.probe.domain;

import static org.assertj.core.api.Assertions.assertThat;

import erp.shared.domain.Result;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProbeDocumentTest {

    @Test
    void draftBecomesApproved() {
        assertThat(document(ProbeStatus.DRAFT).approve())
                .isEqualTo(Result.ok(document(ProbeStatus.APPROVED)));
    }

    @Test
    void approvingAgainChangesNothing() {
        var approved = document(ProbeStatus.APPROVED);

        assertThat(approved.approve()).isEqualTo(Result.ok(approved));
    }

    @Test
    void cancelledIsRefused() {
        var cancelled = document(ProbeStatus.CANCELLED);

        assertThat(cancelled.approve()).isEqualTo(Result.refused(ProbeErrors.NOT_DRAFT));
        assertThat(cancelled.rename("D-2")).isEqualTo(Result.refused(ProbeErrors.NOT_DRAFT));
    }

    private static ProbeDocument document(ProbeStatus status) {
        return new ProbeDocument(new UUID(0, 1), "D-1", status, 1);
    }
}
