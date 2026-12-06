package vysh.analyze;

import io.javalin.http.NotFoundResponse;
import vysh.Api.Artifact;
import vysh.Api.Report;
import vysh.Http;

import java.util.function.Function;

public class Analyze {
    private final Reports reports;
    private final Function<String, Artifact> loadArtifact;
    private final BuildCheck checker;

    Analyze(Reports reports, Function<String, Artifact> loadArtifact, BuildCheck checker) {
        this.reports = reports;
        this.loadArtifact = loadArtifact;
        this.checker = checker;
    }

    Report analyze(String id) throws Exception {
        var existing = reports.find(id);
        if (existing.isPresent()) return existing.get();

        var report = checker.check(loadArtifact.apply(id));
        reports.save(report);
        return report;
    }

    public static void main(String[] args) throws Exception {
        var reports = new Reports("jdbc:sqlite:reports.db");
        var service = new Analyze(reports,
                id -> Http.call("store", "GET", "/artifacts/" + id, null, Artifact.class),
                new BuildCheck(new SourceCheck(), new ZipCheck()));

        Http.server()
                .put("/reports/{id}", ctx -> ctx.json(service.analyze(ctx.pathParam("id"))))
                .get("/reports/{id}", ctx -> ctx.json(reports.find(ctx.pathParam("id"))
                        .orElseThrow(() -> new NotFoundResponse("Отчёт не найден"))))
                .get("/assignments/{assignment}/reports", ctx -> ctx.json(reports.summary(ctx.pathParam("assignment"))))
                .start(8080);
    }
}
