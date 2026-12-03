package vysh.analyze;

import vysh.Api.Report;
import vysh.Api.Summary;
import vysh.Http;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Optional;

final class Reports {
    private final String url;

    Reports(String url) throws SQLException {
        this.url = url;
        try (var db = DriverManager.getConnection(url); var sql = db.createStatement()) {
            sql.execute("CREATE TABLE IF NOT EXISTS reports(id TEXT PRIMARY KEY, assignment TEXT, data TEXT)");
            sql.execute("CREATE INDEX IF NOT EXISTS by_assignment ON reports(assignment)");
        }
    }

    void save(Report report) throws Exception {
        try (var db = DriverManager.getConnection(url);
             var sql = db.prepareStatement("INSERT INTO reports VALUES (?, ?, ?) ON CONFLICT(id) DO NOTHING")) {
            sql.setString(1, report.submission().id().toString());
            sql.setString(2, report.submission().assignmentId());
            sql.setString(3, Http.JSON.writeValueAsString(report));
            sql.executeUpdate();
        }
    }

    Optional<Report> find(String id) throws Exception {
        try (var db = DriverManager.getConnection(url);
             var sql = db.prepareStatement("SELECT data FROM reports WHERE id = ?")) {
            sql.setString(1, id);
            try (var rows = sql.executeQuery()) {
                return rows.next() ? Optional.of(Http.JSON.readValue(rows.getString(1), Report.class))
                                   : Optional.empty();
            }
        }
    }

    Summary summary(String assignment) throws Exception {
        var reports = new ArrayList<Report>();
        try (var db = DriverManager.getConnection(url);
             var sql = db.prepareStatement("SELECT data FROM reports WHERE assignment = ? ORDER BY rowid DESC")) {
            sql.setString(1, assignment);
            try (var rows = sql.executeQuery()) {
                while (rows.next()) reports.add(Http.JSON.readValue(rows.getString(1), Report.class));
            }
        }
        int passed = (int) reports.stream().filter(Report::success).count();
        return new Summary(reports.size(), passed, reports.size() - passed, reports);
    }
}
