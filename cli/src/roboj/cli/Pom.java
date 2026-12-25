package roboj.cli;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

/**
 * What a library says about itself in its {@code .pom}: what it needs to work. Part of it is usually
 * written in another one, its parent, and the versions in a third one.
 */
record Pom(String packaging, Library movedTo, List<Need> needs, Map<String, Need> versions) {
    /** A library that another one asks for. What is not written there is null. */
    record Need(String group, String name, String version, String scope, String type, String classifier, boolean optional, Set<String> without) {
        String id() {
            return group + ":" + name;
        }

        /** Tests, and what the phone or a server would provide, are not part of the app. */
        boolean goesInApp() {
            return !optional && (scope == null || scope.equals("compile") || scope.equals("runtime"));
        }

        /** Completes it with what is written for all of them in one place. */
        private Need completed(Need common) {
            if (common == null) return this;
            Set<String> all = new HashSet<>(without);
            all.addAll(common.without);
            return new Need(group, name, version == null ? common.version : version, scope == null ? common.scope : scope, type, classifier, optional || common.optional, all);
        }
    }

    /** Reads them, each one only once. */
    static final class Reader {
        private static final int DEEPEST = 30;
        private static final Pattern VARIABLE = Pattern.compile("\\$\\{([^}]+)}");

        private final Repository repository;
        private final Map<Library, Pom> known = new HashMap<>();

        Reader(Repository repository) {
            this.repository = repository;
        }

        /** Null if the repository does not have it. */
        Pom read(Library library) throws IOException {
            return read(library, 0);
        }

        private Pom read(Library library, int depth) throws IOException {
            if (depth > DEEPEST) throw new IOException("The .pom of " + library + " never ends");
            Pom done = known.get(library);
            if (done != null) return done;
            // From the oldest ancestor to this one: what is written later wins.
            List<Element> family = new ArrayList<>();
            for (Library l = library; l != null; l = parent(family.getFirst())) {
                Element xml = xml(l);
                if (xml == null && family.isEmpty()) return null;
                if (xml == null) throw new IOException(l + " is missing, and " + library + " needs it");
                family.addFirst(xml);
                if (family.size() > DEEPEST) throw new IOException("The .pom of " + library + " never ends");
            }
            Map<String, String> variables = new HashMap<>();
            for (Element e : family) for (Element v : children(child(e, "properties"))) variables.put(v.getTagName(), v.getTextContent().strip());
            for (String prefix : List.of("project.", "pom.", "")) {
                variables.put(prefix + "groupId", library.group());
                variables.put(prefix + "artifactId", library.name());
                variables.put(prefix + "version", library.version());
            }
            Library above = parent(family.getLast());
            if (above != null) {
                variables.put("project.parent.version", above.version());
                variables.put("project.parent.groupId", above.group());
            }

            Map<String, Need> versions = new LinkedHashMap<>(), imported = new LinkedHashMap<>(), needs = new LinkedHashMap<>();
            for (Element e : family) {
                for (Element d : children(child(child(e, "dependencyManagement"), "dependencies"))) {
                    Need n = need(d, variables);
                    if ("import".equals(n.scope)) {
                        Pom other = n.version == null ? null : read(new Library(n.group, n.name, n.version), depth + 1);
                        if (other != null) other.versions.forEach(imported::putIfAbsent);
                    } else if (n.classifier == null) {
                        versions.put(n.id(), n);
                    }
                }
                for (Element d : children(child(e, "dependencies"))) {
                    Need n = need(d, variables);
                    needs.put(n.id() + ":" + n.classifier, n);
                }
            }
            imported.forEach(versions::putIfAbsent);

            Element moved = child(child(family.getLast(), "distributionManagement"), "relocation");
            Library movedTo = moved == null ? null : new Library(text(moved, "groupId", library.group(), variables), text(moved, "artifactId", library.name(), variables), text(moved, "version", library.version(), variables));
            Pom pom = new Pom(text(family.getLast(), "packaging", "jar", variables), movedTo, needs.values().stream().map(n -> n.completed(versions.get(n.id()))).toList(), versions);
            known.put(library, pom);
            return pom;
        }

        private Element xml(Library l) throws IOException {
            byte[] data = repository.read(l.path("pom"));
            if (data == null) return null;
            try {
                DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
                f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
                return f.newDocumentBuilder().parse(new ByteArrayInputStream(data)).getDocumentElement();
            } catch (ParserConfigurationException | SAXException e) {
                throw new IOException("The .pom of " + l + " cannot be read: " + e.getMessage(), e);
            }
        }

        private static Library parent(Element pom) {
            Element p = child(pom, "parent");
            return p == null ? null : new Library(text(p, "groupId", "", Map.of()), text(p, "artifactId", "", Map.of()), text(p, "version", "", Map.of()));
        }

        private static Need need(Element d, Map<String, String> variables) {
            Set<String> without = new HashSet<>();
            for (Element x : children(child(d, "exclusions"))) without.add(text(x, "groupId", "*", variables) + ":" + text(x, "artifactId", "*", variables));
            return new Need(text(d, "groupId", "", variables), text(d, "artifactId", "", variables), text(d, "version", null, variables), text(d, "scope", null, variables),
                    text(d, "type", "jar", variables), text(d, "classifier", null, variables), "true".equals(text(d, "optional", null, variables)), without);
        }

        // ---- XML ----

        private static List<Element> children(Element e) {
            List<Element> out = new ArrayList<>();
            for (Node n = e == null ? null : e.getFirstChild(); n != null; n = n.getNextSibling()) if (n instanceof Element x) out.add(x);
            return out;
        }

        private static Element child(Element e, String name) {
            for (Element x : children(e)) if (x.getTagName().equals(name)) return x;
            return null;
        }

        private static String text(Element e, String name, String missing, Map<String, String> variables) {
            Element x = child(e, name);
            String s = x == null ? "" : x.getTextContent().strip();
            // A variable can have another one inside.
            for (int i = 0; i < DEEPEST && s.contains("${"); i++) {
                String next = VARIABLE.matcher(s).replaceAll(m -> Matcher.quoteReplacement(variables.getOrDefault(m.group(1), m.group())));
                if (next.equals(s)) break;
                s = next;
            }
            return s.isEmpty() ? missing : s;
        }
    }
}
