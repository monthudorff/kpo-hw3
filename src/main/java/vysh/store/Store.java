package vysh.store;

import io.javalin.http.NotFoundResponse;
import vysh.Api.Artifact;
import vysh.Api.Submission;
import vysh.Http;

import java.sql.DriverManager;

public class Store {
    private static final String DB = "jdbc:sqlite:artifacts.db";

    public static void main(String[] args) throws Exception {
        try (var db = DriverManager.getConnection(DB); var sql = db.createStatement()) {
            sql.execute("CREATE TABLE IF NOT EXISTS artifacts(id TEXT PRIMARY KEY, metadata TEXT, content BLOB)");
        }
        Http.server().post("/artifacts", ctx -> {
            var artifact = ctx.bodyAsClass(Artifact.class);
            var submission = artifact.submission();
            try (var db = DriverManager.getConnection(DB);
                 var sql = db.prepareStatement("INSERT INTO artifacts VALUES (?, ?, ?)")) {
                sql.setString(1, submission.id().toString());
                sql.setString(2, Http.JSON.writeValueAsString(submission));
                sql.setBytes(3, artifact.content());
                sql.executeUpdate();
            }
            ctx.status(201).json(submission);
        }).get("/artifacts/{id}", ctx -> {
            try (var db = DriverManager.getConnection(DB);
                 var sql = db.prepareStatement("SELECT metadata, content FROM artifacts WHERE id = ?")) {
                sql.setString(1, ctx.pathParam("id"));
                try (var row = sql.executeQuery()) {
                    if (!row.next()) throw new NotFoundResponse("Сдача не найдена");
                    var submission = Http.JSON.readValue(row.getString(1), Submission.class);
                    ctx.json(new Artifact(submission, row.getBytes(2)));
                }
            }
        }).start(8080);
    }
}
