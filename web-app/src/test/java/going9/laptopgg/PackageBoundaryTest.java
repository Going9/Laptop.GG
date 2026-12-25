package going9.laptopgg;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PackageBoundaryTest {
    private static final Map<String, Integer> LAYER = Map.of(
            "web", 0, "advice", 1, "ai", 1, "insight", 1, "comment", 1,
            "pricing", 2, "catalog", 2);

    @Test
    void packagesNeverImportAnUpperLayer() throws IOException {
        Path root = Files.isDirectory(Path.of("src/main/java/going9/laptopgg"))
                ? Path.of("src/main/java/going9/laptopgg") : Path.of("web-app/src/main/java/going9/laptopgg");
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String relative = root.relativize(file).toString().replace('\\', '/');
                if (!relative.contains("/")) continue;
                String source = relative.substring(0, relative.indexOf('/'));
                Integer sourceLayer = LAYER.get(source);
                if (sourceLayer == null) continue;
                String text = Files.readString(file);
                for (String line : text.split("\\R")) {
                    String trimmed = line.trim();
                    if (!trimmed.startsWith("import going9.laptopgg.")) continue;
                    String target = trimmed.substring("import going9.laptopgg.".length());
                    String pkg = target.contains(".") ? target.substring(0, target.indexOf('.')) : target;
                    Integer targetLayer = LAYER.get(pkg);
                    assertThat(targetLayer == null || targetLayer >= sourceLayer)
                            .as("%s imports upper layer %s", relative, pkg).isTrue();
                }
            }
        }
    }
}
