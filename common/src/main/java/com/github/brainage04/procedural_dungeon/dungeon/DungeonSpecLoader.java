package com.github.brainage04.procedural_dungeon.dungeon;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public enum DungeonSpecLoader {
    ;

    public static final @NotNull String SOURCE_SPECS_PROPERTY = "procedural_dungeon.source_specs";

    private static final @NotNull Gson GSON = new Gson();
    private static final @NotNull String RESOURCE_ROOT = "/procedural_dungeon/";
    private static final @NotNull Path SOURCE_ROOT =
            Path.of("common/src/main/resources/procedural_dungeon");

    static @NotNull JsonObject load(final @NotNull String fileName) {
        return load(fileName, Path.of("").toAbsolutePath());
    }

    public static @NotNull JsonObject load(
            final @NotNull String fileName, final @NotNull Path workingDirectory) {
        final Path specPath =
                Boolean.getBoolean(SOURCE_SPECS_PROPERTY)
                        ? resolveSourcePath(fileName, workingDirectory)
                        : null;
        if (specPath != null) {
            try (Reader reader = Files.newBufferedReader(specPath, StandardCharsets.UTF_8)) {
                return parse(reader, specPath.toString());
            } catch (IOException e) {
                throw new IllegalStateException("Failed to read dungeon spec: " + specPath, e);
            }
        }

        final String resourcePath = RESOURCE_ROOT + fileName;
        final InputStream resource = DungeonSpecLoader.class.getResourceAsStream(resourcePath);
        if (resource == null) {
            throw new IllegalStateException(
                    "Failed to find dungeon spec resource: " + resourcePath);
        }
        try (Reader reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return parse(reader, resourcePath);
        } catch (IOException e) {
            throw new IllegalStateException(
                    "Failed to read dungeon spec resource: " + resourcePath, e);
        }
    }

    static @NotNull JsonObject parse(
            final @NotNull Reader reader, final @NotNull String source) {
        final JsonObject spec;
        try {
            spec = GSON.fromJson(reader, JsonObject.class);
        } catch (JsonParseException e) {
            throw new IllegalStateException("Failed to parse dungeon spec: " + source, e);
        }
        if (spec == null) {
            throw new IllegalStateException("Dungeon spec is empty: " + source);
        }
        return spec;
    }

    private static @Nullable Path resolveSourcePath(
            final @NotNull String fileName, final @NotNull Path workingDirectory) {
        Path currentDirectory = workingDirectory.toAbsolutePath();
        while (currentDirectory != null) {
            final Path specPath = currentDirectory.resolve(SOURCE_ROOT).resolve(fileName);
            if (Files.exists(specPath)) {
                return specPath;
            }

            currentDirectory = currentDirectory.getParent();
        }

        return null;
    }
}
