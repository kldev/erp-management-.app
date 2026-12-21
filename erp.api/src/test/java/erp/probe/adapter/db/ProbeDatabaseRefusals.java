package erp.probe.adapter.db;

import erp.probe.domain.ProbeErrors;
import erp.shared.adapter.db.DatabaseRefusal;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ProbeDatabaseRefusals {

    @Bean
    DatabaseRefusal probeNumberTaken() {
        return DatabaseRefusal.forConstraint("probe_document_number_key", ProbeErrors.NUMBER_TAKEN);
    }

    @Bean
    DatabaseRefusal probeNotEnough() {
        return DatabaseRefusal.forState("ER903", ProbeErrors.NOT_ENOUGH);
    }
}
