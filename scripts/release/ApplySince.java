// Disclaimer: this here is written by Claude
//
// Fills in `since` for everything that is new since the last release
//
//   java scripts/release/ApplySince.java <last tag> <since> [--dry]
//   e.g. java scripts/release/ApplySince.java v4.1.0 v4.2.0
//
// New means the class, method, constructor, field or package didn't exist in <last tag>.
// Those get `since = "<since>"` added to their @API, if the @API has no since yet.
// Everything that is @Deprecated now but wasn't in <last tag> gets `since = "<since>"` added to the @Deprecated.
// An existing since is never touched, and nothing gets an @API it doesn't have already.
//
// Uses javac's own parser, so it needs a JDK (the one Gradle uses is fine)
import com.sun.source.tree.*;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.Trees;

import javax.tools.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class ApplySince {
    static final Path ROOT = Path.of("").toAbsolutePath();
    static final Set<String> SKIPPED_MODULES = Set.of("docs");

    record Source(String path, String text) {}

    record Edit(int pos, int end, String text) {}

    record Change(String path, int line, String what, String annotation) {}

    /** What one version of the code declares: every key, and the keys that are @Deprecated. */
    static final class Index {
        final Set<String> declared = new HashSet<>();
        final Set<String> deprecated = new HashSet<>();
    }

    public static void main(String[] args) throws Exception {
        List<String> plain = Arrays.stream(args).filter(a -> !a.startsWith("--")).toList();
        boolean dry = Arrays.asList(args).contains("--dry");
        if (plain.size() != 2) {
            System.err.println("usage: java scripts/ApplySince.java <last tag> <since> [--dry]");
            System.exit(2);
        }
        String base = plain.get(0), since = plain.get(1);

        Index old = new Index();
        for (Parsed p : parse(oldSources(base))) index(p, old);

        List<Change> changes = new ArrayList<>();
        for (Parsed p : parse(currentSources())) {
            List<Edit> edits = new ArrayList<>();
            apply(p, old, since, edits, changes);
            if (edits.isEmpty() || dry) continue;
            StringBuilder text = new StringBuilder(p.source.text);
            edits.sort(Comparator.comparingInt(Edit::pos).reversed());
            for (Edit e : edits) text.replace(e.pos, e.end, e.text);
            Files.writeString(ROOT.resolve(p.source.path), text, StandardCharsets.UTF_8);
        }

        for (Change c : changes) {
            System.out.printf("%s:%d  %s  (%s)%n", c.path, c.line, c.what, c.annotation);
        }
        long files = changes.stream().map(Change::path).distinct().count();
        System.out.printf("%s since = \"%s\" on %d declaration(s) in %d file(s)%n",
                dry ? "would add" : "added", since, changes.size(), files);
    }

    // sources

    static boolean wanted(String path) {
        if (!path.endsWith(".java") || path.endsWith("module-info.java")) return false;
        int slash = path.indexOf('/');
        return slash > 0 && !SKIPPED_MODULES.contains(path.substring(0, slash))
                && path.substring(slash).startsWith("/src/main/java/");
    }

    static List<Source> currentSources() throws IOException {
        List<Source> sources = new ArrayList<>();
        try (Stream<Path> files = Files.walk(ROOT)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String path = ROOT.relativize(file).toString().replace(File.separatorChar, '/');
                if (wanted(path)) sources.add(new Source(path, Files.readString(file, StandardCharsets.UTF_8)));
            }
        }
        return sources;
    }

    static List<Source> oldSources(String ref) throws IOException, InterruptedException {
        Process ls = new ProcessBuilder("git", "ls-tree", "-r", "-z", "--name-only", ref).directory(ROOT.toFile()).start();
        String listing = new String(ls.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (ls.waitFor() != 0) throw new IllegalStateException("can't list " + ref + ", does the tag exist?");
        List<String> paths = Arrays.stream(listing.split("\0")).filter(ApplySince::wanted).toList();

        Process cat = new ProcessBuilder("git", "cat-file", "--batch").directory(ROOT.toFile()).start();
        List<Source> sources = new ArrayList<>();
        Thread writer = new Thread(() -> {
            try (Writer w = new OutputStreamWriter(cat.getOutputStream(), StandardCharsets.UTF_8)) {
                for (String path : paths) w.write(ref + ":" + path + "\n");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
        writer.start();
        try (InputStream in = new BufferedInputStream(cat.getInputStream())) {
            for (String path : paths) {
                String[] header = readLine(in).split(" ");
                int size = Integer.parseInt(header[2]);
                sources.add(new Source(path, new String(in.readNBytes(size), StandardCharsets.UTF_8)));
                in.read(); // newline after the content
            }
        }
        writer.join();
        if (cat.waitFor() != 0) throw new IllegalStateException("git cat-file failed");
        return sources;
    }

    static String readLine(InputStream in) throws IOException {
        StringBuilder b = new StringBuilder();
        for (int c; (c = in.read()) != '\n'; ) {
            if (c < 0) throw new EOFException();
            b.append((char) c);
        }
        return b.toString();
    }

    // parsing

    record Parsed(Source source, CompilationUnitTree unit, SourcePositions positions) {}

    static List<Parsed> parse(List<Source> sources) throws IOException {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        Map<URI, Source> byUri = new HashMap<>();
        List<JavaFileObject> files = new ArrayList<>();
        for (Source s : sources) {
            URI uri = URI.create("string:///" + s.path);
            byUri.put(uri, s);
            files.add(new SimpleJavaFileObject(uri, JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return s.text;
                }
            });
        }
        JavacTask task = (JavacTask) javac.getTask(null, null, d -> {}, List.of("-proc:none"), null, files);
        SourcePositions positions = Trees.instance(task).getSourcePositions();
        List<Parsed> parsed = new ArrayList<>();
        for (CompilationUnitTree unit : task.parse()) {
            parsed.add(new Parsed(byUri.get(unit.getSourceFile().toUri()), unit, positions));
        }
        return parsed;
    }

    // walking

    interface Visitor {
        void visit(String key, String what, List<? extends AnnotationTree> annotations);
    }

    static void index(Parsed p, Index into) {
        walk(p, (key, what, annotations) -> {
            into.declared.add(key);
            if (annotations.stream().anyMatch(a -> named(a, "Deprecated"))) into.deprecated.add(key);
        });
    }

    static void apply(Parsed p, Index old, String since, List<Edit> edits, List<Change> changes) {
        walk(p, (key, what, annotations) -> {
            for (AnnotationTree a : annotations) {
                boolean api = named(a, "API") && !old.declared.contains(key);
                boolean deprecated = named(a, "Deprecated") && !old.deprecated.contains(key);
                if ((api || deprecated) && !hasSince(a)) {
                    edits.add(addSince(p, a, since));
                    long line = p.unit.getLineMap().getLineNumber(p.positions.getStartPosition(p.unit, a));
                    changes.add(new Change(p.source.path, (int) line, what, api ? "@API" : "@Deprecated"));
                }
            }
        });
    }

    /** Hands every package, type, method, constructor and field to the visitor, but nothing inside method bodies. */
    static void walk(Parsed p, Visitor v) {
        String pkg = p.unit.getPackageName() == null ? "" : p.unit.getPackageName().toString();
        if (p.source.path.endsWith("package-info.java")) {
            if (p.unit.getPackage() != null) v.visit("package " + pkg, "package " + pkg, p.unit.getPackage().getAnnotations());
            return;
        }
        for (Tree t : p.unit.getTypeDecls()) {
            if (t instanceof ClassTree c) walkType(c, pkg.isEmpty() ? "" : pkg + ".", v);
        }
    }

    static void walkType(ClassTree type, String prefix, Visitor v) {
        String name = prefix + type.getSimpleName();
        v.visit(name, name, type.getModifiers().getAnnotations());
        for (Tree member : type.getMembers()) {
            switch (member) {
                case ClassTree inner -> walkType(inner, name + ".", v);
                case MethodTree m -> {
                    String method = m.getName().contentEquals("<init>") ? type.getSimpleName().toString() : m.getName().toString();
                    StringJoiner params = new StringJoiner(", ", "(", ")");
                    for (VariableTree param : m.getParameters()) params.add(normalize(param.getType()));
                    v.visit(name + "#" + method + params, name + "." + method + params, m.getModifiers().getAnnotations());
                }
                case VariableTree f -> v.visit(name + "." + f.getName(), name + "." + f.getName(), f.getModifiers().getAnnotations());
                default -> {}
            }
        }
    }

    static final Pattern TYPE_ANNOTATION = Pattern.compile("@[\\w.]+(\\([^)]*\\))?\\s*");

    /** The parameter type without annotations, generics, packages or spaces, so only real signature changes count as new. */
    static String normalize(Tree type) {
        String s = TYPE_ANNOTATION.matcher(type.toString()).replaceAll("");
        StringBuilder out = new StringBuilder();
        int depth = 0;
        for (char c : s.toCharArray()) {
            if (c == '<') depth++;
            else if (c == '>') depth--;
            else if (depth == 0 && !Character.isWhitespace(c)) out.append(c);
        }
        String result = out.toString();
        int array = result.indexOf('[');
        return result.substring(result.lastIndexOf('.', array < 0 ? result.length() : array) + 1);
    }

    static boolean named(AnnotationTree a, String simpleName) {
        String n = a.getAnnotationType().toString();
        return n.equals(simpleName) || n.endsWith("." + simpleName);
    }

    static boolean hasSince(AnnotationTree a) {
        return a.getArguments().stream().anyMatch(arg ->
                arg instanceof AssignmentTree as && as.getVariable().toString().equals("since"));
    }

    // applying

    static Edit addSince(Parsed p, AnnotationTree a, String since) {
        int start = (int) p.positions.getStartPosition(p.unit, a);
        int end = (int) p.positions.getEndPosition(p.unit, a);
        String text = p.source.text.substring(start, end);
        String arg = "since = \"" + since + "\"";
        if (!text.endsWith(")")) return new Edit(end, end, "(" + arg + ")");
        int close = end - 1;
        Matcher empty = Pattern.compile("\\(\\s*\\)$").matcher(text);
        return new Edit(close, close, empty.find() ? arg : ", " + arg);
    }
}
