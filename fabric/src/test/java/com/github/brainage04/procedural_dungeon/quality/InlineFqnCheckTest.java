package com.github.brainage04.procedural_dungeon.quality;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Comparator;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.Test;

/**
 * The strict-mode gate of {@code tools/fqn-imports.sh}: an inline fully-qualified type name that an
 * import could express fails the check, one that a local clash explains stays, and the rewrite is
 * idempotent.
 *
 * <p>{@code inlineFqnCheck} runs the same command over the tree whenever the build runs with {@code
 * -PstrictQuality=true}; this test proves that it fires.
 */
final class InlineFqnCheckTest {
    private static final @NotNull Path REPO =
            Path.of(System.getProperty("procedural_dungeon.repo_root", "..")).toAbsolutePath();
    private static final long CHECK_TIMEOUT_SECONDS = 120L;

    private static final @NotNull String CLASH_FREE =
            "package plain;\n"
                    + "\n"
                    + "class Clean {\n"
                    + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n"
                    + "}\n";

    @Test
    void failsOnAnInlineNameWithoutAClash() throws Exception {
        final Path directory = Files.createTempDirectory("fqn-check");
        try {
            final Path source = write(directory, "plain/Clean.java", CLASH_FREE);
            final Result result = run(directory, "--check");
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
        final Path directory = Files.createTempDirectory("fqn-clash");
        try {
            final String clash =
                    "package clash;\n"
                            + "\n"
                            + "import com.example.ItemStack;\n"
                            + "\n"
                            + "class Clash {\n"
                            + "    Object other = new ItemStack();\n"
                            + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n"
                            + "}\n";
            final Path source = write(directory, "clash/Clash.java", clash);
            final Result result = run(directory, "--check");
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
        final Path directory = Files.createTempDirectory("fqn-write");
        try {
            final Path source = write(directory, "plain/Clean.java", CLASH_FREE);
            assertEquals(0, run(directory, "--write").exit);
            final String written = Files.readString(source);
            assertTrue(written.contains("import net.minecraft.world.item.ItemStack;"), written);
            assertTrue(written.contains("Object field = ItemStack.EMPTY;"), written);
            assertEquals(0, run(directory, "--write").exit);
            assertEquals(written, Files.readString(source), "a second rewrite must change nothing");
            assertEquals(0, run(directory, "--check").exit);
        } finally {
            delete(directory);
        }
    }

    /**
     * The strict lane runs the check next to processResources, which rewrites build/resources while
     * the check runs; a walk that enters build/ then fails on a directory that vanished under it. A
     * directory nobody may list stands in for that one, deterministically: entering it fails the
     * same walk.
     */
    @Test
    void neverEntersABuildOutput() throws Exception {
        final Path directory = Files.createTempDirectory("fqn-build");
        final Path locked =
                Files.createDirectories(directory.resolve("build/resources/main/locked"));
        try {
            write(
                    directory,
                    "src/main/java/plain/Clean.java",
                    "package plain;\n\nclass Clean {\n}\n");
            write(directory, "build/generated/src/main/java/plain/Generated.java", CLASH_FREE);
            Files.setPosixFilePermissions(locked, Set.of());
            assumeFalse(Files.isReadable(locked), "this user can list any directory (root)");
            final Result result = run(directory, "--check");
            assertEquals(0, result.exit, result.output);
            assertTrue(result.output.contains("FQN_SUMMARY mode=check files=1 "), result.output);
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
            delete(directory);
        }
    }

    private static @NotNull Result run(final @NotNull Path directory, final @NotNull String mode)
            throws Exception {
        final ProcessBuilder builder =
                new ProcessBuilder(
                        "bash",
                        REPO.resolve("tools/fqn-imports.sh").toString(),
                        mode,
                        directory.toString());
        builder.directory(REPO.toFile());
        builder.redirectErrorStream(true);
        final Path javaHome = Path.of(System.getProperty("java.home"));
        builder.environment().put("FQN_JAVA", javaHome.resolve("bin/java").toString());
        builder.environment().put("FQN_JAVAC", javaHome.resolve("bin/javac").toString());
        final Process process = builder.start();
        final String output =
                new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertTrue(
                process.waitFor(CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS),
                "the check did not finish: " + output);
        return new Result(process.exitValue(), output);
    }

    private static @NotNull Path write(
            final @NotNull Path directory,
            final @NotNull String relative,
            final @NotNull String content)
            throws IOException {
        final Path file = directory.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static void delete(final @NotNull Path directory) throws IOException {
        try (Stream<Path> walk = Files.walk(directory)) {
            walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        }
    }

    private record Result(int exit, @NotNull String output) {}
}
