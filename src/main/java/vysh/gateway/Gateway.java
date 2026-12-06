package vysh.gateway;

import io.javalin.Javalin;
import io.javalin.http.*;
import vysh.Api.*;
import vysh.Http;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public class Gateway {
    private static final int LIMIT = 10 * 1024 * 1024;

    public static void main(String[] args) {
        app().start(8080);
    }

    static Javalin app() {
        return Http.server()
                .post("/submissions", Gateway::submit)
                .put("/reports/{id}", ctx -> ctx.json(report("PUT", id(ctx))))
                .get("/reports/{id}", ctx -> ctx.json(report("GET", id(ctx))))
                .get("/reports/{id}/view", ctx -> ctx.html(card(report("GET", id(ctx)))))
                .get("/artifacts/{id}", ctx -> {
                    var file = Http.call("store", "GET", "/artifacts/" + id(ctx), null, Artifact.class);
                    ctx.header("Content-Disposition", "attachment; filename*=UTF-8''" + encode(file.submission().filename()))
                            .contentType("application/octet-stream").result(file.content());
                })
                .get("/assignments/{assignment}/reports", ctx -> {
                    String path = "/assignments/" + encode(ctx.pathParam("assignment")) + "/reports";
                    ctx.json(Http.call("analyze", "GET", path, null, Summary.class));
                });
    }

    private static void submit(Context ctx) throws Exception {
        UploadedFile file;
        try {
            file = ctx.uploadedFile("file");
        } catch (Exception e) {
            // Javalin пробрасывает IOException парсера Jetty без объявления throws.
            if (e instanceof IOException) throw new BadRequestResponse("Некорректная форма multipart/form-data");
            throw e;
        }
        String student = ctx.formParam("student");
        String assignment = ctx.formParam("assignment_id");
        if (file == null || file.filename().isBlank() || student == null || student.isBlank()
                || assignment == null || !assignment.matches("[\\p{L}0-9_-]{1,64}")) {
            throw new BadRequestResponse("Нужны student, assignment_id (буквы, цифры, _ или -) и file");
        }
        if (file.size() > LIMIT) throw new HttpResponseException(413, "Файл больше 10 МиБ");

        var submission = new Submission(UUID.randomUUID(), student.strip(), assignment,
                file.filename(), Instant.now().toString());
        try (var stream = file.content()) {
            Http.call("store", "POST", "/artifacts", new Artifact(submission, stream.readAllBytes()), Submission.class);
        }
        try {
            ctx.status(201).json(report("PUT", submission.id()));
        } catch (HttpResponseException e) {
            ctx.status(e.getStatus()).json(Map.of("error", e.getMessage(), "submissionId", submission.id(),
                    "retry", "PUT /reports/" + submission.id()));
        }
    }

    private static UUID id(Context ctx) {
        try {
            return UUID.fromString(ctx.pathParam("id"));
        } catch (IllegalArgumentException e) {
            throw new BadRequestResponse("Ожидается UUID сдачи");
        }
    }

    private static Report report(String method, UUID id) {
        return Http.call("analyze", method, "/reports/" + id, null, Report.class);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String card(Report report) {
        var s = report.submission();
        return """
                <!doctype html><html lang="ru"><meta charset="utf-8">
                <meta name="viewport" content="width=device-width,initial-scale=1">
                <title>ВышBuild · Отчёт</title>
                <style>
                body{background:#f3f5fa;color:#16233a;font:17px system-ui;margin:8vh auto;padding:16px;max-width:540px}
                main{background:white;border-radius:18px;padding:32px;overflow-wrap:anywhere;border-top:6px solid %s}
                small{color:#53627b}h1{font-size:26px}a{color:#2459b8}
                </style><main><small>ВышBuild / %s</small><h1>%s</h1>
                <p>%s</p><hr><p>%s · <a href="/artifacts/%s">%s</a></p><small>%s</small></main></html>
                """.formatted(report.success() ? "#168352" : "#c03644", escape(s.assignmentId()),
                report.success() ? "Проверка пройдена" : "Проверка не пройдена", escape(report.details()),
                escape(s.student()), s.id(), escape(s.filename()), escape(s.submittedAt()));
    }
}
