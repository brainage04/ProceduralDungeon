package com.github.brainage04.procedural_dungeon.quality;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The strict-mode gate of {@code tools/fqn-imports.sh}: an inline fully-qualified type name that an
 * import could express fails the check, one that a local clash explains stays, and the rewrite is
 * idempotent.
 *
 * <p>{@code inlineFqnCheck} runs the same command over the tree whenever the build runs with {@code
 * -PstrictQuality=true}; this test proves that it fires.
 */
class InlineFqnCheckTest {
    private static final Path REPO =
            Path.of(System.getProperty("procedural_dungeon.repo_root", "..")).toAbsolutePath();

    private static final String CLASH_FREE =
            "package plain;\n"
                    + "\n"
                    + "class Clean {\n"
                    + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n"
                    + "}\n";

    @Test
    void failsOnAnInlineNameWithoutAClash() throws Exception {
        Path directory = Files.createTempDirectory("fqn-check");
        try {
            Path source = write(directory, "plain/Clean.java", CLASH_FREE);
            Result result = run(directory, "--check");
            assertEquals(1, result.exit, result.output);
            assertTrue(
                    result.output.contains(
                            "inline net.minecraft.world.item.ItemStack has no clash"),
                    result.output);
            assertTrue(result.output.contains("Clean.java:4"), result.output);
            assertEquals(CLASH_FREE, Files.readString(source), "the check must not write");
        } finally {
            delete(directory);
        }
    }

    @Test
    void keepsAnInlineNameThatAClashExplains() throws Exception {
        Path directory = Files.createTempDirectory("fqn-clash");
        try {
            String clash =
                    "package clash;\n"
                            + "\n"
                            + "import com.example.ItemStack;\n"
                            + "\n"
                            + "class Clash {\n"
                            + "    Object other = new ItemStack();\n"
                            + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n"
                            + "}\n";
            Path source = write(directory, "clash/Clash.java", clash);
            Result result = run(directory, "--check");
            assertEquals(0, result.exit, result.output);
            assertTrue(
                    result.output.contains("kept net.minecraft.world.item.ItemStack"),
                    result.output);
            assertEquals(clash, Files.readString(source), "the check must not write");
        } finally {
            delete(directory);
        }
    }

    @Test
    void writeIsIdempotent() throws Exception {
        Path directory = Files.createTempDirectory("fqn-write");
        try {
            Path source = write(directory, "plain/Clean.java", CLASH_FREE);
            assertEquals(0, run(directory, "--write").exit);
            String written = Files.readString(source);
            assertTrue(written.contains("import net.minecraft.world.item.ItemStack;"), written);
            assertTrue(written.contains("Object field = ItemStack.EMPTY;"), written);
            assertEquals(0, run(directory, "--write").exit);
            assertEquals(written, Files.readString(source), "a second rewrite must change nothing");
            assertEquals(0, run(directory, "--check").exit);
        } finally {
            delete(directory);
        }
    }

    private static Result run(Path directory, String mode) throws Exception {
        ProcessBuilder builder =
                new ProcessBuilder(
                        "bash",
                        REPO.resolve("tools/fqn-imports.sh").toString(),
                        mode,
                        directory.toString());
        builder.directory(REPO.toFile());
        builder.redirectErrorStream(true);
        Path javaHome = Path.of(System.getProperty("java.home"));
        builder.environment().put("FQN_JAVA", javaHome.resolve("bin/java").toString());
        builder.environment().put("FQN_JAVAC", javaHome.resolve("bin/javac").toString());
        Process process = builder.start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(process.waitFor(120, TimeUnit.SECONDS), "the check did not finish: " + output);
        return new Result(process.exitValue(), output);
    }

    private static Path write(Path directory, String relative, String content) throws IOException {
        Path file = directory.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static void delete(Path directory) throws IOException {
        try (Stream<Path> walk = Files.walk(directory)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        }
    }

    private record Result(int exit, String output) {}
}
