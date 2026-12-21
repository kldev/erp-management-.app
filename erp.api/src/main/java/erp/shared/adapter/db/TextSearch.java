package erp.shared.adapter.db;

import jakarta.persistence.criteria.Predicate;
import java.util.Arrays;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Looks for a part of a text regardless of case. */
public final class TextSearch {

    private TextSearch() {}

    /** True for every row when there is nothing to look for. */
    public static <T> Specification<T> containing(String text, String... columns) {
        return (row, _, where) -> {
            if (text == null || text.isBlank()) {
                return where.conjunction();
            }
            // The characters % and _ typed by a person mean themselves.
            var escaped = text.strip().toLowerCase(Locale.ROOT).replaceAll("([\\\\%_])", "\\\\$1");
            var pattern = "%" + escaped + "%";
            return where.or(
                    Arrays.stream(columns)
                            .map(column -> where.like(where.lower(row.get(column)), pattern, '\\'))
                            .toArray(Predicate[]::new));
        };
    }
}
