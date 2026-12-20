package erp.shared.adapter.db;

import erp.shared.domain.Refusal;

/**
 * Tells which refusal stands behind a SQLSTATE or a violated unique constraint. Each module
 * declares its own as beans, so shared code does not know any module.
 */
public record DatabaseRefusal(String key, Refusal refusal) {

    public static DatabaseRefusal forState(String sqlState, Refusal refusal) {
        return new DatabaseRefusal(sqlState, refusal);
    }

    public static DatabaseRefusal forConstraint(String constraint, Refusal refusal) {
        return new DatabaseRefusal(constraint, refusal);
    }
}
