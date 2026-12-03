package vysh.analyze;

import vysh.Api.Artifact;
import vysh.analyze.BuildCheck.Result;

import java.io.IOException;
import java.nio.file.Files;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;

final class ZipCheck implements BuildCheck.Strategy {
    @Override
    public Result check(Artifact artifact) throws IOException {
        // Читаем только каталог ZIP. Содержимое файлов не распаковываем.
        var temp = Files.createTempFile("submission-", ".zip");
        try {
            Files.write(temp, artifact.content());
            try (var zip = new ZipFile(temp.toFile())) {
                boolean found = zip.stream().anyMatch(entry -> !entry.isDirectory() && entry.getSize() > 0
                        && !entry.getName().startsWith("__MACOSX/") && SourceCheck.isSource(entry.getName()));
                return new Result(found, found ? "В ZIP найден исходник" : "В ZIP нет непустых исходников");
            } catch (ZipException e) {
                return new Result(false, "Некорректный ZIP");
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
