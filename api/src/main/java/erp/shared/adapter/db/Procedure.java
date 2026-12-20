package erp.shared.adapter.db;

import org.springframework.jdbc.core.simple.JdbcClient;

/** One database procedure: parameters as record components and the way to call it. */
public interface Procedure<T> {

    T call(JdbcClient db);
}
