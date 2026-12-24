package roboj.map;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import roboj.device.Position;

/**
 * Reads GeoJSON with the JSON library you already use: RoboJ does not bring one.
 *
 * <pre>
 * for (GeoJson.Feature f : GeoJson.read(text, t -> gson.fromJson(t, Map.class))) {
 *     for (Shape s : f.shapes()) map.add(s);
 *     for (Position p : f.points()) map.marker(p, new IconView(Icon.PIN));
 * }
 * </pre>
 */
public final class GeoJson {
    private GeoJson() {}

    /** One element of the file, with its data and what it has to draw. */
    public record Feature(Map<?, ?> properties, List<Position> points, List<Shape> shapes) {
        /** A piece of its data as text, or an empty one if it does not have it. */
        public String text(String name) {
            Object v = properties.get(name);
            return v == null ? "" : String.valueOf(v);
        }
    }

    /** {@code parser} turns JSON into maps, lists, texts and numbers. */
    public static List<Feature> read(String text, Function<String, ? extends Map<?, ?>> parser) {
        List<Feature> out = new ArrayList<>();
        collect(parser.apply(text), out);
        return out;
    }

    private static void collect(Map<?, ?> o, List<Feature> out) {
        String type = String.valueOf(o.get("type"));
        switch (type) {
            case "FeatureCollection" -> {
                for (Object f : list(o.get("features"), type)) collect((Map<?, ?>) f, out);
            }
            case "Feature" -> {
                Object about = o.get("properties"), geometry = o.get("geometry");
                Feature f = new Feature(about instanceof Map<?, ?> m ? m : Map.of(), new ArrayList<>(), new ArrayList<>());
                if (geometry instanceof Map<?, ?> g) geometry(g, f);
                out.add(f);
            }
            default -> {
                Feature f = new Feature(Map.of(), new ArrayList<>(), new ArrayList<>());
                geometry(o, f);
                out.add(f);
            }
        }
    }

    private static void geometry(Map<?, ?> g, Feature f) {
        String type = String.valueOf(g.get("type"));
        if (type.equals("GeometryCollection")) {
            for (Object each : list(g.get("geometries"), type)) geometry((Map<?, ?>) each, f);
            return;
        }
        List<?> at = list(g.get("coordinates"), type);
        if (at.isEmpty()) return;
        switch (type) {
            case "Point" -> f.points().add(position(at));
            case "MultiPoint" -> f.points().addAll(line(at));
            case "LineString" -> f.shapes().add(Shape.line(line(at)));
            case "MultiLineString" -> f.shapes().add(Shape.of(lines(at), false));
            case "Polygon" -> f.shapes().add(Shape.of(lines(at), true));
            case "MultiPolygon" -> {
                for (Object each : at) f.shapes().add(Shape.of(lines(list(each, type)), true));
            }
            default -> throw new IllegalArgumentException("GeoJSON: unknown type \"" + type + "\"");
        }
    }

    private static List<?> list(Object o, String type) {
        if (o instanceof List<?> l) return l;
        throw new IllegalArgumentException("GeoJSON: a " + type + " without its list");
    }

    private static List<List<Position>> lines(List<?> all) {
        List<List<Position>> out = new ArrayList<>();
        for (Object each : all) out.add(line(list(each, "line")));
        return out;
    }

    private static List<Position> line(List<?> all) {
        List<Position> out = new ArrayList<>();
        for (Object each : all) out.add(position(list(each, "point")));
        return out;
    }

    /** GeoJSON writes the longitude first. */
    private static Position position(List<?> p) {
        return new Position(((Number) p.get(1)).doubleValue(), ((Number) p.get(0)).doubleValue());
    }
}
