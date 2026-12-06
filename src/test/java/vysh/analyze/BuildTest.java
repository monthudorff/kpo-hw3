package vysh.analyze;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import vysh.Api.*;

import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

class BuildTest {
    private final BuildCheck checker = new BuildCheck(new SourceCheck(), new ZipCheck());

    private Artifact artifact(String name, byte[] bytes) {
        var submission = new Submission(UUID.randomUUID(), "Анна", "ДЗ-3", name, "2026-01-01T00:00:00Z");
        return new Artifact(submission, bytes);
    }

    private Report check(String name, byte[] bytes) throws Exception {
        return checker.check(artifact(name, bytes));
    }

    @Test void selectsStrategyByFilename() throws Exception {
        var custom = new BuildCheck(file -> new BuildCheck.Result(true, "source"),
                                    file -> new BuildCheck.Result(false, "zip"));
        assertEquals("source", custom.check(artifact("Main.java", new byte[1])).details());
        assertEquals("zip", custom.check(artifact("project.ZIP", new byte[1])).details());
        assertEquals("Файл пуст", custom.check(artifact("empty.zip", new byte[0])).details());
    }

    @Test void retryUsesSavedReportWithoutStore(@TempDir Path dir) throws Exception {
        var reports = new Reports("jdbc:sqlite:" + dir.resolve("reports.db"));
        var file = artifact("Main.java", "class Main {}".getBytes());
        String id = file.submission().id().toString();
        var service = new Analyze(reports, requestedId -> {
            assertEquals(id, requestedId);
            return file;
        }, checker);
        var first = service.analyze(id);
        assertTrue(first.success());

        var offline = new Analyze(reports, ignored -> fail("Лишнее обращение к Store"), checker);
        assertEquals(first, offline.analyze(id));
        assertEquals(1, reports.summary("ДЗ-3").total());
    }

    @Test void sources() throws Exception {
        assertTrue(check("Main.java", "class Main {}".getBytes()).success());
        assertFalse(check("empty.java", new byte[0]).success());
        assertFalse(check("README.md", "text".getBytes()).success());
        assertFalse(check("bad.zip", "broken".getBytes()).success());
    }

    @Test void archives() throws Exception {
        assertTrue(check("src.ZIP", zip("src/Main.java", "class Main {}")).success());
        assertFalse(check("src.zip", zip("src/Main.java", "")).success());
        assertFalse(check("docs.zip", zip("README.md", "text")).success());
    }

    private byte[] zip(String name, String text) throws Exception {
        var bytes = new ByteArrayOutputStream();
        try (var out = new ZipOutputStream(bytes)) {
            out.putNextEntry(new ZipEntry(name));
            out.write(text.getBytes());
        }
        return bytes.toByteArray();
    }

    @Test void reportsPersistWithoutDuplicates(@TempDir Path dir) throws Exception {
        String url = "jdbc:sqlite:" + dir.resolve("reports.db");
        var reports = new Reports(url);
        var passed = check("Main.java", "class Main {}".getBytes());
        reports.save(passed);
        reports.save(passed);
        reports.save(check("empty.java", new byte[0]));
        var reopened = new Reports(url);
        assertEquals(passed, reopened.find(passed.submission().id().toString()).orElseThrow());
        var summary = reopened.summary("ДЗ-3");
        assertEquals(2, summary.total());
        assertEquals(1, summary.passed());
        assertEquals(1, summary.failed());
        assertEquals(0, reopened.summary("ДЗ-2").total());
    }
}
