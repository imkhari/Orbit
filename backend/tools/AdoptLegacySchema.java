import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import org.flywaydb.core.Flyway;

/** One-off, explicit adoption of the legacy public schema matching migrations V1-V3. */
public class AdoptLegacySchema {
    private static final List<String> TABLES = List.of("boards", "calendar_connections", "focus_sessions",
        "password_reset_tokens", "refresh_tokens", "streak_histories", "subtasks", "task_captures",
        "task_mutations", "tasks", "users");
    private static final List<String> MIGRATIONS = List.of("V1__orbit_schema.sql",
        "V2__task_offline_mutations.sql", "V3__task_resume_note.sql");
    private static final List<String> INDEXES = List.of(
        "CREATE INDEX idx_boards_user ON public.boards (user_id)",
        "CREATE INDEX idx_tasks_user ON public.tasks (user_id)",
        "CREATE INDEX idx_tasks_board ON public.tasks (board_id)",
        "CREATE INDEX idx_subtasks_task ON public.subtasks (task_id)",
        "CREATE INDEX idx_focus_sessions_user_created ON public.focus_sessions (user_id, created_at)");

    public static void main(String[] args) {
        try {
            run(args);
        } catch (Exception failure) {
            // JDBC/Flyway exceptions may contain connection details or offending private rows.
            String state = failure instanceof SQLException sql ? " SQLSTATE=" + sql.getSQLState() : "";
            System.err.println("Adoption stopped: " + failure.getClass().getSimpleName() + state
                + ". No automatic baseline bypass. Check target, schema and backup privately.");
            System.exit(1);
        }
    }

    private static void run(String[] args) throws Exception {
        if (args.length != 3 || !(args[0].equals("check") || args[0].equals("apply"))) {
            throw new IllegalArgumentException("Usage: check|apply expected-host expected-database");
        }
        boolean apply = args[0].equals("apply");
        try (var paths = Files.list(Path.of("src/main/resources/db/migration"))) {
            requireEqual("adoption tool supports V1-V3 only", new TreeSet<>(MIGRATIONS),
                new TreeSet<>(paths.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".sql")).toList()));
        }
        String url = required("DB_URL"), user = required("DB_USERNAME"), password = required("DB_PASSWORD");
        URI target = URI.create(url.startsWith("jdbc:") ? url.substring(5) : "invalid:");
        if (!"postgresql".equals(target.getScheme()) || target.getUserInfo() != null
            || !args[1].equals(target.getHost()) || !('/' + args[2]).equals(target.getPath())
            || args[1].contains("-pooler.")
            || target.getQuery() != null && target.getQuery().matches("(?i).*(password|user|currentschema|options)=.*")) {
            throw new IllegalArgumentException("Use the explicitly confirmed direct host/database, without credentials in URL");
        }
        if (apply && !"yes".equals(System.getenv("ORBIT_ADOPTION_BACKUP_CONFIRMED"))) {
            throw new IllegalArgumentException("A verified backup and stopped writers are required before apply");
        }
        Flyway flyway = Flyway.configure().dataSource(url, user, password).schemas("public")
            .locations("filesystem:src/main/resources/db/migration").baselineVersion("3")
            .baselineDescription("Verified legacy Orbit V1-V3").baselineOnMigrate(false).cleanDisabled(true).load();
        try (Connection connection = DriverManager.getConnection(url, user, password)) {
            execute(connection, "SET lock_timeout = '5s'");
            execute(connection, "SET statement_timeout = '60s'");
            execute(connection, "SET TIME ZONE 'UTC'");
            execute(connection, "SET search_path = pg_catalog");
            execute(connection, "SELECT pg_advisory_lock(72618, 3)");
            try {
                connection.setAutoCommit(false);
                String tableLock = String.join(", ", TABLES.stream().map(t -> "public." + t).toList());
                execute(connection, "LOCK TABLE " + tableLock + " IN SHARE ROW EXCLUSIVE MODE");
                Map<String, String> before = snapshot(connection);
                boolean history = !rows(connection, "SELECT 1 FROM pg_tables WHERE schemaname='public' "
                    + "AND tablename='flyway_schema_history'").isEmpty();
                String reference = "orbit_adoption_" + UUID.randomUUID().toString().replace("-", "");
                execute(connection, "CREATE SCHEMA " + reference);
                execute(connection, "SET LOCAL search_path = " + reference + ", pg_catalog");
                for (String migration : MIGRATIONS) {
                    execute(connection, Files.readString(Path.of("src/main/resources/db/migration", migration)));
                }
                execute(connection, "SET LOCAL search_path = pg_catalog");
                requireEqual("tables", tableNames(connection, reference), tableNames(connection, "public"));
                requireEqual("columns/types/nullability/defaults", columns(connection, reference), columns(connection, "public"));
                if (!history) {
                    reconcile(connection, reference);
                }
                requireEqual("primary/unique/foreign keys", constraints(connection, reference), constraints(connection, "public"));
                requireEqual("indexes", indexes(connection, reference), indexes(connection, "public"));
                requireEqual("application data", before, snapshot(connection));
                execute(connection, "DROP SCHEMA " + reference + " CASCADE");
                if (!apply) {
                    connection.rollback();
                    if (history) flyway.validate();
                    System.out.println("CHECK passed: V1-V3 equivalent after proposed additions; all DDL rolled back; 11 tables unchanged.");
                    return;
                }
                connection.commit();
                connection.setAutoCommit(true);
                if (!history) flyway.baseline();
                flyway.validate();
                // This adoption tool must not run future migrations implicitly.
                if (flyway.info().pending().length != 0) {
                    throw new IllegalStateException("Pending migrations require the normal migration workflow");
                }
                requireEqual("application data after baseline", before, snapshot(connection));
                System.out.println("APPLY passed: Flyway V3 verified; 11 application tables unchanged; rerun is safe.");
            } finally {
                if (!connection.getAutoCommit()) connection.rollback();
                connection.setAutoCommit(true);
                execute(connection, "SELECT pg_advisory_unlock(72618, 3)");
            }
        }
    }

    private static void reconcile(Connection connection, String reference) throws SQLException {
        // Add only the eight known legacy gaps. Wrong existing definitions fail validation.
        for (String ddl : INDEXES) {
            String name = ddl.split(" ")[2];
            if (!indexes(connection, "public").containsAll(indexes(connection, reference, name))) {
                execute(connection, ddl);
                System.out.println("Proposed index: " + name);
            }
        }
        Set<String> expected = constraints(connection, reference), actual = constraints(connection, "public");
        for (String table : List.of("calendar_connections", "refresh_tokens", "password_reset_tokens")) {
            String signature = table + "|f|FOREIGN KEY (user_id) REFERENCES users(id)|false|false|true";
            if (expected.contains(signature) && !actual.contains(signature)) {
                execute(connection, "ALTER TABLE public." + table + " ADD CONSTRAINT " + table
                    + "_user_id_fkey FOREIGN KEY (user_id) REFERENCES public.users(id)");
                System.out.println("Proposed user FK: " + table);
            }
        }
    }

    private static Set<String> tableNames(Connection c, String schema) throws SQLException {
        return rows(c, "SELECT tablename FROM pg_tables WHERE schemaname='" + schema
            + "' AND tablename <> 'flyway_schema_history' ORDER BY 1");
    }

    private static Set<String> columns(Connection c, String schema) throws SQLException {
        return rows(c, "SELECT t.relname, a.attname, format_type(a.atttypid,a.atttypmod), a.attnotnull, "
            + "coalesce(pg_get_expr(d.adbin,d.adrelid),''), a.attidentity, a.attgenerated, a.attcollation::regcollation::text "
            + "FROM pg_attribute a JOIN pg_class t ON t.oid=a.attrelid JOIN pg_namespace n ON n.oid=t.relnamespace "
            + "LEFT JOIN pg_attrdef d ON d.adrelid=t.oid AND d.adnum=a.attnum WHERE n.nspname='" + schema
            + "' AND t.relkind='r' AND t.relname<>'flyway_schema_history' AND a.attnum>0 AND NOT a.attisdropped")
            .stream().map(value -> value.replace("|timestamp(6) with time zone|", "|timestamp with time zone|"))
            .collect(java.util.stream.Collectors.toCollection(TreeSet::new));
    }

    private static Set<String> constraints(Connection c, String schema) throws SQLException {
        // Extra Hibernate enum CHECKs are retained. Names of equivalent keys are immaterial.
        return normalize(rows(c, "SELECT t.relname, con.contype, pg_get_constraintdef(con.oid), "
            + "con.condeferrable, con.condeferred, con.convalidated FROM pg_constraint con "
            + "JOIN pg_class t ON t.oid=con.conrelid JOIN pg_namespace n ON n.oid=t.relnamespace "
            + "WHERE n.nspname='" + schema + "' AND t.relname<>'flyway_schema_history' AND con.contype IN ('p','u','f')"), schema);
    }

    private static Set<String> indexes(Connection c, String schema) throws SQLException {
        return indexes(c, schema, null);
    }

    private static Set<String> indexes(Connection c, String schema, String name) throws SQLException {
        return normalize(rows(c, "SELECT t.relname, i.indisunique, i.indisvalid, i.indisready, "
            + "substring(pg_get_indexdef(i.indexrelid) FROM ' USING .*') FROM pg_index i "
            + "JOIN pg_class t ON t.oid=i.indrelid JOIN pg_namespace n ON n.oid=t.relnamespace "
            + "WHERE n.nspname='" + schema + "' AND t.relname<>'flyway_schema_history'"
            + (name == null ? "" : " AND i.indexrelid IN (SELECT indexrelid FROM pg_index JOIN pg_class idx ON idx.oid=indexrelid WHERE idx.relname='" + name + "')")), schema);
    }

    private static Set<String> normalize(Set<String> values, String schema) {
        Set<String> result = new TreeSet<>();
        for (String value : values) result.add(value.replace(schema + ".", ""));
        return result;
    }

    private static Map<String, String> snapshot(Connection c) throws SQLException {
        Map<String, String> result = new TreeMap<>();
        for (String table : TABLES) {
            result.put(table, rows(c, "SELECT count(*), md5(coalesce(string_agg(h, '' ORDER BY h),'')) "
                + "FROM (SELECT md5(row_to_json(t)::text) h FROM public." + table + " t) rows").iterator().next());
        }
        return result;
    }

    private static Set<String> rows(Connection c, String sql) throws SQLException {
        Set<String> result = new TreeSet<>();
        try (Statement statement = c.createStatement(); ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                List<String> values = new ArrayList<>();
                for (int i = 1; i <= rs.getMetaData().getColumnCount(); i++) values.add(Objects.toString(rs.getObject(i), ""));
                result.add(String.join("|", values));
            }
        }
        return result;
    }

    private static void execute(Connection c, String sql) throws SQLException {
        try (Statement statement = c.createStatement()) { statement.execute(sql); }
    }

    private static void requireEqual(String label, Object expected, Object actual) {
        if (!expected.equals(actual)) {
            System.err.println("Mismatch: " + label + ". Transaction will roll back; baseline not permitted.");
            if (expected instanceof Set<?> wanted && actual instanceof Set<?> found) {
                wanted.stream().filter(x -> !found.contains(x)).forEach(x -> System.err.println("Expected: " + x));
                found.stream().filter(x -> !wanted.contains(x)).forEach(x -> System.err.println("Found: " + x));
            }
            throw new IllegalStateException("Schema or data mismatch");
        }
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing environment variable");
        return value;
    }
}
