package erp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Text checks of SQL. They do not understand SQL built at run time, which is why EXECUTE in a
 * procedure is reported too.
 */
final class SqlRules {

    private static final Pattern JAVA_COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|(?m)^\\s*//.*$");
    private static final Pattern JOINED_TEXT = Pattern.compile("\"\\s*\\+\\s*\"");
    private static final Pattern JAVA_WRITE =
            Pattern.compile(
                    "(?i)\\b(insert\\s+into|delete\\s+from|merge\\s+into|truncate\\s+(table\\s+)?\\w+"
                            + "|update\\s+[\\w.]+(\\s+(as\\s+)?\\w+)?\\s+set)\\b");

    private static final Pattern SQL_COMMENT = Pattern.compile("(?s)/\\*.*?\\*/|--[^\\n]*");
    private static final Pattern CREATE_TABLE =
            Pattern.compile("(?i)\\bcreate\\s+table\\s+(?:if\\s+not\\s+exists\\s+)?([\\w.]+)");
    private static final Pattern SQL_WRITE =
            Pattern.compile(
                    "(?i)\\b(?:(?:insert\\s+into|delete\\s+from|merge\\s+into|truncate(?:\\s+table)?)"
                            + "\\s+(?:only\\s+)?([\\w.]+)"
                            + "|update\\s+(?:only\\s+)?(\\w+\\.\\w+|\\w+(?=\\s+set\\b)))");
    private static final Pattern DYNAMIC_SQL =
            Pattern.compile("(?i)\\bexecute\\b(?!\\s+(on|function|procedure)\\b)");

    private SqlRules() {}

    /** SQL that changes data, found in Java source. */
    static List<String> writesInJava(String source) {
        var text = JOINED_TEXT.matcher(JAVA_COMMENT.matcher(source).replaceAll("")).replaceAll("");
        return JAVA_WRITE.matcher(text).results().map(match -> match.group()).toList();
    }

    /**
     * Writes to a table of another module. The key is "module/file", and a table belongs to the
     * module whose file creates it.
     */
    static List<String> foreignWrites(Map<String, String> migrations) {
        var owners = new HashMap<String, String>();
        migrations.forEach((file, sql) ->
                CREATE_TABLE
                        .matcher(withoutComments(sql))
                        .results()
                        .forEach(m -> owners.put(m.group(1).toLowerCase(), moduleOf(file))));

        var problems = new ArrayList<String>();
        migrations.forEach((file, sql) -> {
            var text = withoutComments(sql);
            SQL_WRITE
                    .matcher(text)
                    .results()
                    .map(m -> m.group(1) != null ? m.group(1) : m.group(2))
                    .map(String::toLowerCase)
                    .filter(table -> !moduleOf(file).equals(owners.get(table)))
                    .forEach(table -> problems.add(file + " changes " + table));
            if (DYNAMIC_SQL.matcher(text).find()) {
                problems.add(file + " runs dynamic SQL");
            }
        });
        return problems;
    }

    private static String withoutComments(String sql) {
        return SQL_COMMENT.matcher(sql).replaceAll("");
    }

    private static String moduleOf(String file) {
        return file.substring(0, file.indexOf('/'));
    }
}
