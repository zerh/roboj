import com.sun.source.tree.*;
import com.sun.source.util.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.lang.model.element.Modifier;
import javax.tools.*;

/** Genera lower/res/roboj/api.txt.gz a partir del código del runtime de MobiVM. Uso: java tools/ApiIndex.java salida raíz... */
public class ApiIndex {
    public static void main(String[] a) throws Exception {
        var out = new TreeMap<String, String>();
        var files = new LinkedHashMap<String, Path>();
        for (int i = 1; i < a.length; i++) {
            Path root = Path.of(a[i]);
            try (var s = Files.walk(root)) {
                for (Path p : s.filter(x -> x.toString().endsWith(".java")).toList()) {
                    String rel = root.relativize(p).toString();
                    if (rel.startsWith("java/") || rel.startsWith("javax/")) files.putIfAbsent(rel, p);
                }
            }
        }
        var javac = ToolProvider.getSystemJavaCompiler();
        var fm = javac.getStandardFileManager(null, null, null);
        var task = (JavacTask) javac.getTask(new StringWriter(), fm, d -> {}, List.of("-proc:none"), null, fm.getJavaFileObjectsFromPaths(files.values()));
        var trees = DocTrees.instance(task);
        for (CompilationUnitTree u : task.parse()) {
            var imports = new HashMap<String, String>();
            for (var im : u.getImports()) { String s = im.getQualifiedIdentifier().toString(); imports.put(s.substring(s.lastIndexOf('.') + 1), s); }
            String pkg = u.getPackageName() == null ? "" : u.getPackageName().toString();
            for (Tree t : u.getTypeDecls()) if (t instanceof ClassTree c) type(c, pkg.replace('.', '/') + "/", pkg, imports, u, trees, out, false);
        }
        try (var w = new OutputStreamWriter(new GZIPOutputStream(new FileOutputStream(a[0])), "UTF-8")) {
            for (var e : out.entrySet()) w.write(e.getKey() + e.getValue() + "\n");
        }
        System.out.println(out.size() + " tipos");
    }

    static boolean hidden(CompilationUnitTree u, Tree t, DocTrees trees) {
        String doc = trees.getDocComment(TreePath.getPath(u, t));
        return doc != null && doc.contains("@hide");
    }

    static String name(Tree t) { String s = t.toString().replaceAll("@\\S+\\s+", ""); int g = s.indexOf('<'); return g < 0 ? s : s.substring(0, g); }

    static void type(ClassTree c, String prefix, String pkg, Map<String, String> imports, CompilationUnitTree u, DocTrees trees, Map<String, String> out, boolean inInterface) {
        boolean iface = c.getKind() == Tree.Kind.INTERFACE || c.getKind() == Tree.Kind.ANNOTATION_TYPE;
        var flags = c.getModifiers().getFlags();
        if (!inInterface && !flags.contains(Modifier.PUBLIC) && !flags.contains(Modifier.PROTECTED) && !c.getSimpleName().toString().startsWith("Abstract")) return;
        if (hidden(u, c, trees)) return;
        String self = prefix + c.getSimpleName();
        var b = new StringBuilder();
        var supers = new ArrayList<Tree>(c.getImplementsClause());
        if (c.getExtendsClause() != null) supers.add(c.getExtendsClause());
        b.append('|');
        for (Tree s : supers) { String n = name(s); b.append(imports.getOrDefault(n, n.contains(".") ? n : pkg + "." + n)).append(' '); }
        if (c.getKind() == Tree.Kind.ENUM) b.append("java.lang.Enum ");
        b.append('|');
        boolean ctor = false;
        for (Tree m : c.getMembers()) {
            if (m instanceof MethodTree x) {
                boolean init = x.getName().contentEquals("<init>");
                ctor |= init;
                var f = x.getModifiers().getFlags();
                if ((iface || f.contains(Modifier.PUBLIC) || f.contains(Modifier.PROTECTED)) && !hidden(u, x, trees)) b.append(x.getName()).append('/').append(x.getParameters().size()).append(' ');
            } else if (m instanceof VariableTree x) {
                var f = x.getModifiers().getFlags();
                if ((iface || c.getKind() == Tree.Kind.ENUM || f.contains(Modifier.PUBLIC) || f.contains(Modifier.PROTECTED)) && !hidden(u, x, trees)) b.append(x.getName()).append(' ');
            } else if (m instanceof ClassTree x) type(x, self + "$", pkg, imports, u, trees, out, iface);
        }
        if (!ctor) b.append("<init>/0 ");
        if (c.getKind() == Tree.Kind.ENUM) b.append("values/0 valueOf/1 ");
        out.put(self, b.toString().stripTrailing());
    }
}
