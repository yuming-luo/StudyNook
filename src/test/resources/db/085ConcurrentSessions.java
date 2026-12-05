import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Run after the SQL assertions in a disposable instance. */
class ConcurrentSessions {
    private static final String KEY = "00000000-0000-0000-0000-000000000086";
    private static final String SAVE = "SELECT public.studynook_save_focus_session('" + KEY
            + "', date_trunc('minute', now()) - interval '6 minutes',"
            + " date_trunc('minute', now()) - interval '5 minutes', 51, 'Tea', 'MANUAL', 'UTC')";

    public static void main(String[] args) throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var inserted = new CountDownLatch(1);
        var attemptingRetry = new CountDownLatch(1);
        try {
            var first = executor.submit(() -> {
                try (Connection connection = account(args[0]); Statement sql = connection.createStatement()) {
                    connection.setAutoCommit(false);
                    assertSaved(sql);
                    inserted.countDown();
                    await(attemptingRetry);
                    connection.commit();
                }
                return null;
            });
            var second = executor.submit(() -> {
                await(inserted);
                try (Connection connection = account(args[0]); Statement sql = connection.createStatement()) {
                    attemptingRetry.countDown();
                    assertSaved(sql);
                    try (ResultSet count = sql.executeQuery(
                            "SELECT count(*) FROM public.study_sessions WHERE session_uuid = '" + KEY + "'")) {
                        if (!count.next() || count.getInt(1) != 1) {
                            throw new AssertionError("Concurrent retry duplicated the session");
                        }
                    }
                }
                return null;
            });
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
            System.out.println("Concurrent session retry passed.");
        }
        finally {
            executor.shutdownNow();
        }
    }

    private static Connection account(String url) throws Exception {
        Connection connection = DriverManager.getConnection(url, "study_test", "");
        try (Statement sql = connection.createStatement()) {
            sql.execute("SET ROLE authenticated");
            sql.execute("SET request.jwt.claim.sub = '00000000-0000-0000-0000-000000000001'");
        }
        return connection;
    }

    private static void assertSaved(Statement sql) throws Exception {
        try (ResultSet response = sql.executeQuery(SAVE)) {
            if (!response.next() || !"saved".equals(response.getString(1))) {
                throw new AssertionError("Expected an idempotent save result");
            }
        }
    }

    private static void await(CountDownLatch latch) throws InterruptedException {
        if (!latch.await(5, TimeUnit.SECONDS)) {
            throw new AssertionError("Concurrent worker did not reach the save");
        }
    }
}
