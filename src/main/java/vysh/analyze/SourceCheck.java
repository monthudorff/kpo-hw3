package vysh.analyze;

import vysh.Api.Artifact;
import vysh.analyze.BuildCheck.Result;

import java.util.Locale;
import java.util.Set;

final class SourceCheck implements BuildCheck.Strategy {
    private static final Set<String> EXTENSIONS = Set.of(
            "java", "kt", "py", "c", "cpp", "cs", "go", "js", "ts", "rs", "swift");

    static boolean isSource(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    @Override
    public Result check(Artifact artifact) {
        boolean accepted = isSource(artifact.submission().filename());
        return new Result(accepted, accepted ? "Непустой исходник" : "Неподдерживаемое расширение");
    }
}
