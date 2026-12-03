package vysh.analyze;

import vysh.Api.Artifact;
import vysh.Api.Report;

import java.io.IOException;
import java.util.Locale;

final class BuildCheck {
    interface Strategy {
        Result check(Artifact artifact) throws IOException;
    }

    record Result(boolean success, String details) {}

    private final Strategy source;
    private final Strategy zip;

    BuildCheck(Strategy source, Strategy zip) {
        this.source = source;
        this.zip = zip;
    }

    Report check(Artifact artifact) throws IOException {
        var submission = artifact.submission();
        if (artifact.content().length == 0) return new Report(submission, "FAILED", false, "Файл пуст");

        Strategy strategy = submission.filename().toLowerCase(Locale.ROOT).endsWith(".zip") ? zip : source;
        Result result = strategy.check(artifact);
        return new Report(submission, result.success() ? "PASSED" : "FAILED", result.success(), result.details());
    }
}
