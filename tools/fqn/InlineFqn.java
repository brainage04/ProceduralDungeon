import com.sun.source.tree.BindingPatternTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TypeParameterTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreeScanner;
import com.sun.source.util.Trees;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * Rewrites inline fully-qualified type names into imports, using javac's own parser (no type
 * attribution, no classpath), and reports any that are left.
 *
 * <p>A fully-qualified name (FQN) here is a dotted chain that starts at a known package root, runs
 * through lower-case package segments, and ends at a capitalised type segment: {@code
 * net.minecraft.world.item.ItemStack}, or the prefix of {@code net.minecraft.world.item.Items.AIR}.
 * The prefix up to the first capitalised segment is replaced with that segment and an import is added,
 * unless doing so would change what the simple name means in that file:
 *
 * <ul>
 *   <li>the simple name is already bound to a different type (an import, a type declared in the file,
 *       or a type declared in the file's own package);
 *   <li>two distinct inline FQNs in one file share the simple name;
 *   <li>a variable, parameter, pattern binding or type parameter in the file carries the simple name,
 *       so {@code Item.NORTH} would start meaning a field access.
 * </ul>
 *
 * <p>Those are kept as they are and listed as exceptions with the reason, by both modes.
 *
 * <pre>
 *   InlineFqn --write [ROOT...]     rewrite, idempotent
 *   InlineFqn --check [ROOT...]     report clash-free inline FQNs, exit 1 if any
 *   InlineFqn --self-test           fixtures: the check fires, a clash is kept, write is idempotent
 * </pre>
 *
 * <p>With no ROOT the current directory is scanned. A root may be a project directory (every {@code
 * {@code src/<set>/java} below it is used) or a source root itself.
 */
public enum InlineFqn {
    ;

    private static final int MIN_FQN_SEGMENTS = 3;

    /** Package roots whose inline use this tool shortens. */
    private static final Set<String> ROOTS = Set.of("net", "com", "org", "io", "java", "javax", "jakarta");

    private static final Set<String> SKIP_DIRS = Set.of("build", ".git", ".gradle", ".idea", "run", "node_modules", "out");

    /** Java keywords that can begin an expression chain and must never be read as a package root. */
    private static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
            "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
            "volatile", "while", "true", "false", "null", "var", "record", "yield", "sealed", "permits");

    public static void main(final String[] args) {
        String mode = null;
        final List<String> roots = new ArrayList<>();
        for (final String arg : args) {
            if (arg.equals("--write") || arg.equals("--check") || arg.equals("--self-test")) {
                if (mode != null) {
                    usage("only one mode at a time");
                }
                mode = arg.substring(2);
            } else if (arg.startsWith("-")) {
                usage("unknown option " + arg);
            } else {
                roots.add(arg);
            }
        }
        if (mode == null) {
            usage("a mode is required");
        }
        if (mode.equals("self-test")) {
            System.exit(selfTest());
        }
        if (roots.isEmpty()) {
            roots.add(".");
        }
        int code;
        try {
            code = run(mode, roots);
        } catch (IOException failure) {
            System.err.println("fqn-imports: " + failure.getMessage());
            code = 2;
        }
        System.exit(code);
    }

    private static void usage(final String problem) {
        System.err.println("fqn-imports: " + problem);
        System.err.println("usage: InlineFqn --write|--check [ROOT...] | --self-test");
        System.exit(2);
    }

    private static int run(final String mode, final List<String> roots) throws IOException {
        final boolean write = mode.equals("write");
        final List<Path> sourceRoots = discoverSourceRoots(roots);
        if (sourceRoots.isEmpty()) {
            System.err.println("fqn-imports: no src/*/java directory under " + roots);
            return 2;
        }
        final List<Path> files = new ArrayList<>();
        for (final Path sourceRoot : sourceRoots) {
            for (final Path path : walkPruned(sourceRoot, false)) {
                if (path.getFileName().toString().endsWith(".java")) {
                    files.add(path);
                }
            }
        }
        files.sort(Comparator.comparing(Path::toString));

        int violations = 0;
        int failures = 0;
        int rewrittenFiles = 0;
        int rewrittenNames = 0;
        final Map<String, Integer> keptReasons = new TreeMap<>();
        final StringBuilder report = new StringBuilder();
        for (final Path file : files) {
            final Path sourceRoot = rootOf(sourceRoots, file);
            final Analysis analysis;
            try {
                analysis = analyse(file, sourceRoot);
            } catch (ParseFailure failure) {
                System.err.println("fqn-imports: " + failure.getMessage());
                failures++;
                continue;
            }
            for (final Kept kept : analysis.kept) {
                keptReasons.merge(kept.reason, 1, Integer::sum);
                report.append(analysis.display).append(':').append(kept.line).append(": kept ")
                        .append(kept.fqn).append(" (").append(kept.reason).append(")\n");
            }
            if (analysis.violations.isEmpty()) {
                continue;
            }
            if (!write) {
                for (int i = 0; i < analysis.violations.size(); i++) {
                    final Violation violation = analysis.violations.get(i);
                    report.append(analysis.display).append(':').append(violation.line).append(": inline ")
                            .append(violation.fqn).append(" has no clash; import it\n");
                }
                violations += analysis.violations.size();
                continue;
            }
            if (analysis.rewritten == null) {
                System.err.println("fqn-imports: " + analysis.display + ": produced no rewritten text");
                return 2;
            }
            rewrittenFiles++;
            rewrittenNames += analysis.violations.size();
            Files.writeString(file, analysis.rewritten, StandardCharsets.UTF_8);
        }
        final PrintStream out = report.toString().isEmpty() ? System.out : System.out;
        out.print(report);
        System.out.println("FQN_SUMMARY mode=" + mode + " files=" + files.size()
                + " clashFree=" + (write ? rewrittenNames : violations)
                + " rewrittenFiles=" + rewrittenFiles
                + " kept=" + keptReasons.values().stream().mapToInt(Integer::intValue).sum());
        for (final Map.Entry<String, Integer> entry : keptReasons.entrySet()) {
            System.out.println("FQN_KEPT " + entry.getValue() + " " + entry.getKey());
        }
        if (failures > 0) {
            System.err.println("fqn-imports: " + failures + " file(s) could not be processed");
            return 2;
        }
        return violations > 0 ? 1 : 0;
    }

    private static Path rootOf(final List<Path> sourceRoots, final Path file) {
        Path best = sourceRoots.get(0);
        for (final Path candidate : sourceRoots) {
            if (file.startsWith(candidate) && candidate.getNameCount() > best.getNameCount()) {
                best = candidate;
            }
        }
        return best;
    }

    /** Every {@code src/<set>/java} directory below the given roots, plus roots that are source roots themselves. */
    static List<Path> discoverSourceRoots(final List<String> roots) throws IOException {
        final Set<Path> found = new LinkedHashSet<>();
        for (final String root : roots) {
            final Path start = Paths.get(root).toAbsolutePath().normalize();
            if (!Files.isDirectory(start)) {
                continue;
            }
            for (final Path path : walkPruned(start, true)) {
                if (isSourceRoot(path)) {
                    found.add(path);
                }
            }
        }
        if (found.isEmpty()) {
            // No gradle source set: every directory that directly holds Java files is a source root.
            for (final String root : roots) {
                final Path start = Paths.get(root).toAbsolutePath().normalize();
                if (!Files.isDirectory(start)) {
                    continue;
                }
                for (final Path path : walkPruned(start, true)) {
                    if (containsJava(path)) {
                        found.add(path);
                    }
                }
            }
        }
        final List<Path> sorted = new ArrayList<>(found);
        sorted.sort(Comparator.comparing(Path::toString));
        // Drop nested source roots: a root that contains another one is only its parent directory.
        final List<Path> minimal = new ArrayList<>();
        for (final Path candidate : sorted) {
            boolean nested = false;
            for (final Path other : sorted) {
                if (!other.equals(candidate) && candidate.startsWith(other)) {
                    nested = true;
                    break;
                }
            }
            if (!nested) {
                minimal.add(candidate);
            }
        }
        return minimal;
    }

    /**
     * The directories ({@code directories}) or regular files below {@code start}, never entering a directory
     * the tool skips. Pruning, not filtering afterwards, is what keeps the walk out of {@code build/}: the strict
     * lane runs this next to processResources, which deletes and rewrites build/resources while a walk inside it
     * lists it, and the walk then fails with NoSuchFileException.
     */
    private static List<Path> walkPruned(final Path start, final boolean directories) throws IOException {
        final List<Path> found = new ArrayList<>();
        Files.walkFileTree(start, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(
                    final Path directory, final BasicFileAttributes attributes) {
                if (!directory.equals(start) && SKIP_DIRS.contains(directory.getFileName().toString())) {
                    return FileVisitResult.SKIP_SUBTREE;
                }
                if (directories) {
                    found.add(directory);
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(
                    final Path file, final BasicFileAttributes attributes) {
                // A symbolic link arrives here without being entered; Files.is* follows it, so a linked directory
                // still counts as one.
                if (!file.equals(start) && SKIP_DIRS.contains(file.getFileName().toString())) {
                    return FileVisitResult.CONTINUE;
                }
                if (directories ? Files.isDirectory(file) : Files.isRegularFile(file)) {
                    found.add(file);
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return found;
    }

    private static boolean isSourceRoot(final Path path) {
        final Path parent = path.getParent();
        final Path grandparent = parent == null ? null : parent.getParent();
        return path.getFileName().toString().equals("java")
                && grandparent != null && grandparent.getFileName().toString().equals("src");
    }

    /** True when {@code path} is a directory that directly holds Java files (a source root given on the command line). */
    private static boolean containsJava(final Path path) {
        try (Stream<Path> list = Files.list(path)) {
            return list.anyMatch(child -> Files.isRegularFile(child)
                    && child.getFileName().toString().endsWith(".java"));
        } catch (IOException ignored) {
            return false;
        }
    }

    // ---------------------------------------------------------------- analysis

    private static final class Analysis {
        final Path file;
        final String display;
        final String original;
        final String filePackage;
        final List<Violation> violations = new ArrayList<>();
        final List<Kept> kept = new ArrayList<>();
        String rewritten;

        Analysis(
                final Path file,
                final Path sourceRoot,
                final String original,
                final String filePackage) {
            this.file = file;
            String relative;
            try {
                relative = Paths.get("").toAbsolutePath().normalize().relativize(file).toString();
            } catch (IllegalArgumentException outsideWorkingDirectory) {
                relative = file.toString();
            }
            this.display = relative;
            this.original = original;
            this.filePackage = filePackage;
        }
    }

    private static final class Violation {
        final String fqn;
        final String simpleName;
        final int start;
        final int end;
        final int line;

        Violation(
                final String fqn,
                final String simpleName,
                final int start,
                final int end,
                final int line) {
            this.fqn = fqn;
            this.simpleName = simpleName;
            this.start = start;
            this.end = end;
            this.line = line;
        }
    }

    private static final class Kept {
        final String fqn;
        final int line;
        final String reason;

        Kept(final String fqn, final int line, final String reason) {
            this.fqn = fqn;
            this.line = line;
            this.reason = reason;
        }
    }

    private static final class ParseFailure extends Exception {
        ParseFailure(final String message) {
            super(message);
        }
    }

    /** A candidate inline FQN found in the AST, before the clash decision. */
    private static final class Candidate {
        final String fqn;
        final String simpleName;
        final int start;
        final int end;
        final int line;

        Candidate(
                final String fqn,
                final String simpleName,
                final int start,
                final int end,
                final int line) {
            this.fqn = fqn;
            this.simpleName = simpleName;
            this.start = start;
            this.end = end;
            this.line = line;
        }
    }

    private static Analysis analyse(final Path file, final Path sourceRoot) throws ParseFailure {
        final String original;
        try {
            original = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException failure) {
            throw new ParseFailure(file + ": " + failure.getMessage());
        }
        final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new ParseFailure("no system Java compiler; run this with a JDK");
        }
        final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        final StandardJavaFileManager fileManager =
                compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
        CompilationUnitTree unit;
        SourcePositions positions;
        final Set<String> declaredTypes = new LinkedHashSet<>();
        final Set<String> declaredValues = new LinkedHashSet<>();
        final Map<String, String> boundTypes = new LinkedHashMap<>();
        final List<Candidate> candidates = new ArrayList<>();
        String filePackage;
        try (StandardJavaFileManager fm = fileManager) {
            final JavacTask task = (JavacTask) compiler.getTask(
                    null, fm, diagnostics,
                    List.of("-proc:none", "-encoding", "UTF-8", "-Xlint:none", "-nowarn"),
                    null, fm.getJavaFileObjects(file.toFile()));
            final TreeScanner<Void, Void> collecting = new TreeScanner<>() {
                @Override
                public Void visitClass(final ClassTree node, final Void unused) {
                    if (node.getSimpleName() != null && !node.getSimpleName().toString().isEmpty()) {
                        declaredTypes.add(node.getSimpleName().toString());
                    }
                    return super.visitClass(node, unused);
                }

                @Override
                public Void visitVariable(final VariableTree node, final Void unused) {
                    declaredValues.add(node.getName().toString());
                    return super.visitVariable(node, unused);
                }

                @Override
                public Void visitBindingPattern(final BindingPatternTree node, final Void unused) {
                    declaredValues.add(node.getVariable().getName().toString());
                    return super.visitBindingPattern(node, unused);
                }

                @Override
                public Void visitTypeParameter(final TypeParameterTree node, final Void unused) {
                    declaredValues.add(node.getName().toString());
                    return super.visitTypeParameter(node, unused);
                }

                @Override
                public Void visitLambdaExpression(
                        final LambdaExpressionTree node, final Void unused) {
                    return super.visitLambdaExpression(node, unused);
                }
            };
            final Iterable<? extends CompilationUnitTree> parsed = task.parse();
            final List<CompilationUnitTree> units = new ArrayList<>();
            parsed.forEach(units::add);
            if (units.size() != 1) {
                throw new ParseFailure(file + ": parsed " + units.size() + " compilation units");
            }
            unit = units.get(0);
            boolean errors = false;
            for (final Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
                if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                    errors = true;
                    System.err.println("fqn-imports: " + file + ":" + diagnostic.getLineNumber() + ": "
                            + diagnostic.getMessage(Locale.ROOT));
                }
            }
            if (errors) {
                throw new ParseFailure(file + ": does not parse");
            }
            positions = Trees.instance(task).getSourcePositions();
            collecting.scan(unit, null);
            filePackage = unit.getPackageName() == null ? "" : unit.getPackageName().toString();
            for (final ImportTree importTree : unit.getImports()) {
                final String name = importTree.getQualifiedIdentifier().toString();
                final String simple = name.substring(name.lastIndexOf('.') + 1);
                if (!importTree.isStatic()) {
                    boundTypes.put(simple, name);
                } else if (!simple.isEmpty() && Character.isUpperCase(simple.charAt(0))) {
                    boundTypes.putIfAbsent(simple, name);
                }
            }
            for (final String type : declaredTypes) {
                boundTypes.putIfAbsent(type, filePackage.isEmpty() ? type : filePackage + "." + type);
            }
            for (final String type : samePackageTypes(sourceRoot, filePackage)) {
                boundTypes.putIfAbsent(type, filePackage.isEmpty() ? type : filePackage + "." + type);
            }
            collectCandidates(unit, positions, candidates);
        } catch (IOException failure) {
            throw new ParseFailure(file + ": " + failure.getMessage());
        }
        final Analysis analysis = new Analysis(file, sourceRoot, original, filePackage);
        if (candidates.isEmpty()) {
            return analysis;
        }
        // Two distinct inline FQNs sharing a simple name in one file stay inline: importing one would make
        // the other's meaning depend on which was chosen.
        final Map<String, Set<String>> bySimple = new LinkedHashMap<>();
        for (final Candidate candidate : candidates) {
            bySimple.computeIfAbsent(candidate.simpleName, key -> new LinkedHashSet<>()).add(candidate.fqn);
        }
        final Set<String> newImports = new LinkedHashSet<>();
        for (final Candidate candidate : candidates) {
            String reason = null;
            if (isPrimitiveLike(candidate.simpleName)) {
                reason = "not a type name";
            } else if (bySimple.get(candidate.simpleName).size() > 1) {
                reason = "another type named " + candidate.simpleName + " is used in this file";
            } else if (declaredValues.contains(candidate.simpleName)) {
                reason = "a variable or type parameter is named " + candidate.simpleName;
            } else {
                final String packageName = packageOf(candidate.fqn);
                final String bound = boundTypes.get(candidate.simpleName);
                if (bound != null && !bound.equals(candidate.fqn)) {
                    reason = bound + " is already bound to that name";
                }
            }
            if (reason != null) {
                analysis.kept.add(new Kept(candidate.fqn, candidate.line, reason));
                continue;
            }
            analysis.violations.add(new Violation(
                    candidate.fqn, candidate.simpleName, candidate.start, candidate.end, candidate.line));
            final String packageName = packageOf(candidate.fqn);
            if (!packageName.equals(filePackage) && !packageName.equals("java.lang")) {
                newImports.add(candidate.fqn);
            }
        }
        if (!newImports.isEmpty() || !analysis.violations.isEmpty()) {
            try {
                analysis.rewritten = apply(analysis, newImports);
            } catch (IllegalStateException oddImportBlock) {
                throw new ParseFailure(file + ": " + oddImportBlock.getMessage());
            }
        }
        if (analysis.violations.isEmpty() && newImports.isEmpty()) {
            return analysis;
        }
        return analysis;
    }

    private static boolean isPrimitiveLike(final String name) {
        return KEYWORDS.contains(name) || name.isEmpty();
    }

    private static String packageOf(final String fqn) {
        final int dot = fqn.lastIndexOf('.');
        return dot < 0 ? "" : fqn.substring(0, dot);
    }

    private static Set<String> samePackageTypes(final Path sourceRoot, final String filePackage) {
        final Set<String> types = new LinkedHashSet<>();
        if (filePackage.isEmpty()) {
            return types;
        }
        final Path directory = sourceRoot.resolve(filePackage.replace('.', '/'));
        if (!Files.isDirectory(directory)) {
            return types;
        }
        try (Stream<Path> list = Files.list(directory)) {
            list.filter(path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith(".java"))
                    .forEach(path -> {
                        final String name = path.getFileName().toString();
                        types.add(name.substring(0, name.length() - ".java".length()));
                    });
        } catch (IOException ignored) {
            // A package directory that cannot be listed simply contributes no same-package types.
        }
        return types;
    }

    private static void collectCandidates(
            final CompilationUnitTree unit,
            final SourcePositions positions,
            final List<Candidate> candidates) {
        final Map<Long, Candidate> byStart = new LinkedHashMap<>();
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitImport(final ImportTree node, final Void ignored) {
                // An import's qualified identifier is a member select too; it is not an inline name.
                return null;
            }

            @Override
            public Void visitMemberSelect(final MemberSelectTree node, final Void ignored) {
                final List<String> segments = new ArrayList<>();
                final List<Tree> nodes = new ArrayList<>();
                if (decompose(node, segments, nodes)) {
                    final int index = typeIndex(segments);
                    if (index > 0) {
                        final Tree target = nodes.get(index);
                        final long start = positions.getStartPosition(unit, target);
                        final long end = positions.getEndPosition(unit, target);
                        if (start >= 0 && end > start) {
                            final String fqn = String.join(".", segments.subList(0, index + 1));
                            final int line = (int) unit.getLineMap().getLineNumber(start);
                            byStart.putIfAbsent(start, new Candidate(
                                    fqn, segments.get(index), (int) start, (int) end, line));
                        }
                    }
                }
                return super.visitMemberSelect(node, ignored);
            }
        }.scan(unit, null);
        candidates.addAll(byStart.values());
        candidates.sort(Comparator.comparingInt(candidate -> candidate.start));
    }

    /** Splits a plain {@code a.b.C} chain into segments and the tree node ending at each segment. */
    private static boolean decompose(
            final ExpressionTree tree, final List<String> segments, final List<Tree> nodes) {
        if (tree instanceof IdentifierTree identifier) {
            final String name = identifier.getName().toString();
            if (name.isEmpty()) {
                return false;
            }
            segments.add(name);
            nodes.add(identifier);
            return true;
        }
        if (tree instanceof MemberSelectTree select) {
            final List<String> innerSegments = new ArrayList<>();
            final List<Tree> innerNodes = new ArrayList<>();
            if (!decompose(select.getExpression(), innerSegments, innerNodes)) {
                return false;
            }
            segments.addAll(innerSegments);
            nodes.addAll(innerNodes);
            segments.add(select.getIdentifier().toString());
            nodes.add(select);
            return true;
        }
        return false;
    }

    /**
     * The index of the first capitalised segment of a chain whose leading segments are a known package root
     * and at least one further lower-case package segment, or -1.
     */
    private static int typeIndex(final List<String> segments) {
        if (segments.size() < MIN_FQN_SEGMENTS || !ROOTS.contains(segments.get(0))) {
            return -1;
        }
        int index = 1;
        while (index < segments.size() - 1 && isPackageSegment(segments.get(index))) {
            index++;
        }
        if (index < 2 || index > segments.size() - 1) {
            return -1;
        }
        final String type = segments.get(index);
        if (!isTypeName(type)) {
            return -1;
        }
        // Every segment after the type belongs to the member access; only a plain prefix is rewritten.
        return index;
    }

    private static boolean isPackageSegment(final String segment) {
        if (segment.isEmpty() || !Character.isLowerCase(segment.charAt(0))) {
            return false;
        }
        for (int i = 0; i < segment.length(); i++) {
            final char c = segment.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '$')) {
                return false;
            }
        }
        return !KEYWORDS.contains(segment);
    }

    private static boolean isTypeName(final String segment) {
        if (segment.isEmpty() || !Character.isUpperCase(segment.charAt(0))) {
            return false;
        }
        for (int i = 0; i < segment.length(); i++) {
            final char c = segment.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '$')) {
                return false;
            }
        }
        return true;
    }

    // --------------------------------------------------------------- rewriting

    /** Replaces each violation with its simple name and folds the new imports into the import block. */
    private static String apply(final Analysis analysis, final Set<String> newImports) {
        final List<Violation> ordered = new ArrayList<>(analysis.violations);
        ordered.sort(Comparator.comparingInt((Violation violation) -> violation.start).reversed());
        final StringBuilder text = new StringBuilder(analysis.original);
        for (final Violation violation : ordered) {
            text.replace(violation.start, violation.end, violation.simpleName);
        }
        if (newImports.isEmpty()) {
            return text.toString();
        }
        return mergeImports(text.toString(), newImports);
    }

    private static String mergeImports(final String text, final Set<String> newImports) {
        final String[] lines = text.split("\n", -1);
        final TreeSet<String> staticImports = new TreeSet<>();
        final TreeSet<String> normalImports = new TreeSet<>();
        int first = -1;
        int last = -1;
        for (int i = 0; i < lines.length; i++) {
            final String stripped = lines[i].strip();
            if (!isImportLine(stripped)) {
                continue;
            }
            if (first < 0) {
                first = i;
            }
            last = i;
        }
        if (first < 0) {
            int packageLine = -1;
            for (int i = 0; i < lines.length; i++) {
                if (lines[i].strip().startsWith("package ")) {
                    packageLine = i;
                    break;
                }
            }
            final List<String> block = new ArrayList<>();
            for (final String fqn : new TreeSet<>(newImports)) {
                block.add("import " + fqn + ";");
            }
            final int at = packageLine + 1;
            final List<String> result = new ArrayList<>();
            boolean inserted = false;
            for (int i = 0; i < lines.length; i++) {
                if (!inserted && (i == at || (packageLine < 0 && i == 0))) {
                    // The import block starts one blank line after the package declaration and ends with
                    // one, so the blank lines the file already had there are not doubled.
                    if (!result.isEmpty() && !result.get(result.size() - 1).isEmpty()) {
                        result.add("");
                    }
                    result.addAll(block);
                    result.add("");
                    inserted = true;
                    while (i < lines.length && lines[i].strip().isEmpty()) {
                        i++;
                    }
                    if (i >= lines.length) {
                        break;
                    }
                }
                result.add(lines[i]);
            }
            if (!inserted) {
                result.add("");
                result.addAll(block);
                result.add("");
            }
            return String.join("\n", result);
        }
        for (int i = first; i <= last; i++) {
            final String stripped = lines[i].strip();
            if (stripped.isEmpty() || isImportLine(stripped)) {
                continue;
            }
            throw new IllegalStateException("a non-import line sits inside the import block: " + stripped);
        }
        for (int i = first; i <= last; i++) {
            final String stripped = lines[i].strip();
            if (!isImportLine(stripped)) {
                continue;
            }
            if (stripped.startsWith("import static ")) {
                staticImports.add(stripped);
            } else {
                normalImports.add(stripped);
            }
        }
        for (final String fqn : new TreeSet<>(newImports)) {
            normalImports.add("import " + fqn + ";");
        }
        final List<String> result = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            if (i == first) {
                for (final String line : staticImports) {
                    result.add(line);
                }
                if (!staticImports.isEmpty() && !normalImports.isEmpty()) {
                    result.add("");
                }
                for (final String line : normalImports) {
                    result.add(line);
                }
            } else if (i >= first && i <= last) {
                continue;
            } else {
                result.add(lines[i]);
            }
        }
        return String.join("\n", result);
    }

    private static boolean isImportLine(final String stripped) {
        if (!stripped.startsWith("import ") || !stripped.endsWith(";")) {
            return false;
        }
        String body = stripped.substring("import ".length(), stripped.length() - 1).strip();
        if (body.startsWith("static ")) {
            body = body.substring("static ".length()).strip();
        }
        if (body.endsWith(".*")) {
            body = body.substring(0, body.length() - 2);
        }
        if (body.isEmpty()) {
            return false;
        }
        for (final String segment : body.split("\\.", -1)) {
            if (segment.isEmpty() || KEYWORDS.contains(segment)) {
                return false;
            }
            if (!Character.isJavaIdentifierStart(segment.charAt(0))) {
                return false;
            }
            for (int i = 1; i < segment.length(); i++) {
                if (!Character.isJavaIdentifierPart(segment.charAt(i))) {
                    return false;
                }
            }
        }
        return true;
    }

    // --------------------------------------------------------------- self-test

    /** Fixtures that prove the check fires, keeps a clash, and that the rewrite is idempotent. */
    private static int selfTest() {
        final Path directory;
        try {
            directory = Files.createTempDirectory("fqn-selftest");
        } catch (IOException failure) {
            System.err.println("fqn-imports: cannot create a temp directory: " + failure.getMessage());
            return 2;
        }
        try {
            int failures = 0;
            final Path plain = write(directory, "plain/Clean.java",
                    "package plain;\n\nclass Clean {\n    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n}\n");
            failures += expect("check fires on a clash-free inline FQN", run("check",
                    List.of(directory.toString())) == 1);
            failures += expect("write rewrites the file", run("write", List.of(directory.toString())) == 0);
            final String afterWrite = Files.readString(plain, StandardCharsets.UTF_8);
            failures += expect("write inserted the import", afterWrite.contains("import net.minecraft.world.item.ItemStack;"));
            failures += expect("write removed the qualifier", afterWrite.contains("ItemStack.EMPTY"));
            failures += expect("check passes after the write", run("check", List.of(directory.toString())) == 0);
            failures += expect("write is idempotent",
                    run("write", List.of(directory.toString())) == 0
                            && Files.readString(plain, StandardCharsets.UTF_8).equals(afterWrite));

            final Path clash = write(directory, "clash/Clash.java",
                    "package clash;\n\nimport com.example.ItemStack;\n\nclass Clash {\n"
                            + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n"
                            + "    Object other = new ItemStack();\n}\n");
            final String clashBefore = Files.readString(clash, StandardCharsets.UTF_8);
            failures += expect("a clash is not reported", run("check", List.of(directory.toString())) == 0);
            failures += expect("a clash is left inline", run("write", List.of(directory.toString())) == 0
                    && Files.readString(clash, StandardCharsets.UTF_8).equals(clashBefore));

            final Path two = write(directory, "two/Two.java",
                    "package two;\n\nclass Two {\n"
                            + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n"
                            + "    Object other = com.example.ItemStack.EMPTY;\n}\n");
            final String twoBefore = Files.readString(two, StandardCharsets.UTF_8);
            failures += expect("two types sharing a simple name are kept", run("write",
                    List.of(directory.toString())) == 0
                    && Files.readString(two, StandardCharsets.UTF_8).equals(twoBefore));

            final Path shadow = write(directory, "shadow/Shadow.java",
                    "package shadow;\n\nclass Shadow {\n"
                            + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n}\n")
                    .toAbsolutePath();
            final String shadowSource = "package shadow;\n\nclass Shadow {\n"
                    + "    static final Holder ItemStack = new Holder();\n"
                    + "    Object field = net.minecraft.world.item.ItemStack.EMPTY;\n"
                    + "    static final class Holder {\n        static final Object EMPTY = null;\n    }\n}\n";
            Files.writeString(shadow, shadowSource, StandardCharsets.UTF_8);
            failures += expect("a shadowing variable keeps the FQN",
                    run("write", List.of(directory.toString())) == 0
                            && Files.readString(shadow, StandardCharsets.UTF_8).equals(shadowSource));

            System.out.println(failures == 0 ? "FQN_SELFTEST ok" : "FQN_SELFTEST failed=" + failures);
            return failures == 0 ? 0 : 1;
        } catch (IOException failure) {
            System.err.println("fqn-imports: self-test: " + failure.getMessage());
            return 2;
        } finally {
            try (Stream<Path> walk = Files.walk(directory)) {
                walk.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException ignored) {
                        // Best effort: the temp directory is disposable.
                    }
                });
            } catch (IOException ignored) {
                // Best effort.
            }
        }
    }

    private static Path write(final Path directory, final String relative, final String content) throws IOException {
        final Path file = directory.resolve(relative);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static int expect(final String description, final boolean ok) {
        System.out.println((ok ? "FQN_SELFTEST_OK " : "FQN_SELFTEST_FAIL ") + description);
        return ok ? 0 : 1;
    }
}
