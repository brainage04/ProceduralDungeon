package com.github.brainage04.procedural_dungeon.structure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

final class BundledStructureDataVersionTest {
    private static final int LEGACY_STRUCTURE_DATA_VERSION = 500;

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final @NotNull List<Path> TEMPLATES =
            List.of(
                    Path.of("common/src/main/generated/data/procedural_dungeon/structure"),
                    Path.of("common/src/main/resources/data/procedural_dungeon/structure"));

    private static @NotNull Path root() {
        return Path.of(System.getProperty("procedural_dungeon.repo_root", ".."))
                .toAbsolutePath()
                .normalize();
    }

    private static int current() {
        return SharedConstants.getCurrentVersion().dataVersion().version();
    }

    private static @NotNull List<Path> templates() throws IOException {
        final List<Path> found = new ArrayList<>();
        for (final Path folder : TEMPLATES) {
            try (Stream<Path> files = Files.walk(root().resolve(folder))) {
                files.filter(path -> path.toString().endsWith(".nbt"))
                        .map(root()::relativize)
                        .forEach(found::add);
            }
        }
        return found.stream().sorted().toList();
    }

    private static @NotNull CompoundTag read(final @NotNull Path file) throws IOException {
        return NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap());
    }

    private static int dataVersion(final @NotNull Path file) throws IOException {
        final CollectFields version =
                new CollectFields(new FieldSelector(IntTag.TYPE, "DataVersion"));
        NbtIo.parseCompressed(file, version, NbtAccounter.unlimitedHeap());
        return version.getResult() instanceof CompoundTag tag
                ? NbtUtils.getDataVersion(tag, LEGACY_STRUCTURE_DATA_VERSION)
                : LEGACY_STRUCTURE_DATA_VERSION;
    }

    private static @NotNull CompoundTag fixed(final @NotNull CompoundTag tag) {
        final int version = NbtUtils.getDataVersion(tag, LEGACY_STRUCTURE_DATA_VERSION);
        final CompoundTag upgraded =
                DataFixTypes.STRUCTURE.updateToCurrentVersion(
                        DataFixers.getDataFixer(), tag.copy(), version);
        return NbtUtils.addCurrentDataVersion(upgraded);
    }

    @Test
    void everyBundledTemplateIsAtTheGamesDataVersion() throws IOException {
        final List<Path> templates = templates();
        assertFalse(templates.isEmpty(), "no bundled templates under " + TEMPLATES);
        final List<String> old = new ArrayList<>();
        for (final Path template : templates) {
            final int version = dataVersion(root().resolve(template));
            if (version != current()) {
                old.add(template + " (DataVersion " + version + ")");
            }
        }
        assertTrue(
                old.isEmpty(),
                "Bundled templates not at the game's DataVersion "
                        + current()
                        + "; every read of them runs the datafixer. Run tools/upgrade_structures.sh: "
                        + old);
    }

    @Test
    void upgradeWhenAsked() throws IOException {
        if (!Boolean.getBoolean("procedural_dungeon.structure_upgrade")) {
            return;
        }
        final Map<String, Integer> changed = new TreeMap<>();
        int upgraded = 0;
        for (final Path template : templates()) {
            final Path file = root().resolve(template);
            final CompoundTag tag = read(file);
            if (NbtUtils.getDataVersion(tag, LEGACY_STRUCTURE_DATA_VERSION) == current()) {
                continue;
            }
            final CompoundTag fixed = fixed(tag);
            differences("", tag, fixed, changed);
            NbtIo.writeCompressed(fixed, file);
            upgraded++;
        }
        System.out.println("STRUCTURE_UPGRADED " + upgraded + " to DataVersion " + current());
        changed.forEach(
                (path, count) -> System.out.println("STRUCTURE_CHANGED " + count + " " + path));
    }

    @Test
    void upgradedTemplatesHoldWhatTheGameReadFromTheOldOnes() throws IOException {
        final String baseline = System.getProperty("procedural_dungeon.structure_baseline");
        if (baseline == null || baseline.isEmpty()) {
            return;
        }
        final Path before = Path.of(baseline);
        final List<Path> templates = templates();
        int compared = 0;
        for (final Path template : templates) {
            final Path old = before.resolve(template);
            assertTrue(Files.isRegularFile(old), "no baseline for " + template);
            final CompoundTag oldFixed = fixed(read(old));
            final CompoundTag shipped = read(root().resolve(template));
            final Map<String, Integer> differences = new TreeMap<>();
            differences("", oldFixed, shipped, differences);
            assertEquals(
                    Map.of(),
                    differences,
                    template + ": the upgraded file differs from the old one as the game read it");
            assertEquals(oldFixed, shipped, template + ": tags differ");
            final StructureTemplate fromOld = new StructureTemplate();
            fromOld.load(BuiltInRegistries.BLOCK, oldFixed);
            final StructureTemplate fromNew = new StructureTemplate();
            fromNew.load(BuiltInRegistries.BLOCK, fixed(shipped));
            assertEquals(
                    fromOld.save(new CompoundTag()),
                    fromNew.save(new CompoundTag()),
                    template + ": the loaded structures differ");
            compared++;
        }
        try (Stream<Path> files = Files.walk(before)) {
            assertEquals(
                    files.filter(path -> path.toString().endsWith(".nbt")).count(),
                    (long) compared,
                    "the baseline holds templates the tree no longer has");
        }
        System.out.println("STRUCTURE_PROVEN " + compared + " templates, 0 differences");
    }

    private static void differences(
            final @NotNull String path,
            final @NotNull Tag a,
            final @NotNull Tag b,
            final @NotNull Map<String, Integer> out) {
        if (a instanceof CompoundTag left && b instanceof CompoundTag right) {
            for (final String key : left.keySet()) {
                if (!right.contains(key)) {
                    out.merge(path + "/" + key + " removed", 1, Integer::sum);
                } else {
                    differences(path + "/" + key, left.get(key), right.get(key), out);
                }
            }
            for (final String key : right.keySet()) {
                if (!left.contains(key)) {
                    out.merge(path + "/" + key + " added", 1, Integer::sum);
                }
            }
        } else if (a instanceof ListTag left && b instanceof ListTag right) {
            if (left.size() != right.size()) {
                out.merge(path + " size", 1, Integer::sum);
            }
            for (int index = 0; index < Math.min(left.size(), right.size()); index++) {
                differences(path + "[]", left.get(index), right.get(index), out);
            }
        } else if (!a.equals(b)) {
            out.merge(path + " value", 1, Integer::sum);
        }
    }
}
