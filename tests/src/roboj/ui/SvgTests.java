package roboj.ui;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import roboj.testing.FakePlatform;

/** Drawings in SVG and sheets of them. */
final class SvgTests {
    private SvgTests() {}

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static Svg svg(String inside) {
        return Svg.read("<?xml version=\"1.0\"?><!DOCTYPE svg [<!ENTITY x \"y\">]><!-- <g> --><svg xmlns=\"x\" viewBox=\"0 0 100 50\">" + inside + "</svg>");
    }

    /** Where the points of an outline are, without its curves. */
    private static String points(Path p) {
        StringBuilder out = new StringBuilder();
        p.replay(new Path.Sink() {
            private void add(String what, float x, float y) { out.append(what).append(Math.round(x * 10) / 10f).append(',').append(Math.round(y * 10) / 10f).append(' '); }
            @Override public void move(float x, float y) { add("M", x, y); }
            @Override public void line(float x, float y) { add("L", x, y); }
            @Override public void cubic(float x1, float y1, float x2, float y2, float x, float y) { add("C", x, y); }
            @Override public void close() { out.append("Z"); }
        });
        return out.toString().strip();
    }

    private static String failure(Runnable action) {
        try {
            action.run();
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        throw new AssertionError("it should have failed");
    }

    static void all(MapTests.Runner on) {
        on.test("svg: the shapes", () -> {
            var s = svg("<rect x='1' y='2' width='10' height='5'/><circle cx=\"10\" cy=\"10\" r=\"5\"/><line x1='0' y1='0' x2='9' y2='9' stroke='red'/><polygon points='0,0 10,0 5 8'/><path d='M1 1h5'/>").shapes();
            check(points(s.get(0).path()).equals("M1.0,2.0 L11.0,2.0 L11.0,7.0 L1.0,7.0 Z"), points(s.get(0).path()));
            check(points(s.get(1).path()).startsWith("M5.0,10.0") && points(s.get(1).path()).contains("C15.0,10.0"), points(s.get(1).path()));
            check(s.get(2).fill() == 0 && s.get(2).stroke() == 0xFFFF0000 && s.get(2).width() == 1, s.get(2));
            check(points(s.get(3).path()).endsWith("L5.0,8.0 Z"), points(s.get(3).path()));
            check(s.get(4).fill() == 0xFF000000 && s.get(4).stroke() == 0, "black, unless it says another");
        });

        on.test("svg: groups pass on their colors, their opacity and their place", () -> {
            var s = svg("<g fill='#f00' opacity='.5' transform='translate(10 5) scale(2)'><g style='opacity: 0.5; stroke: rgb(0, 0, 255); stroke-width: 3px'><rect width='1' height='1'/></g><rect width='1' height='1' fill='none'/></g><g display='none'><rect width='1' height='1'/></g>").shapes();
            check(s.size() == 2, s.size());
            check(s.get(0).fill() == 0x40FF0000 && s.get(0).stroke() == 0x400000FF && s.get(0).width() == 6, Integer.toHexString(s.get(0).fill()));
            check(points(s.get(0).path()).startsWith("M10.0,5.0 L12.0,5.0"), points(s.get(0).path()));
            check(s.get(1).fill() == 0 && s.get(1).stroke() == 0, "none");
            var turned = svg("<rect width='10' height='10' transform='rotate(90 5 5)'/>").shapes().get(0);
            check(points(turned.path()).startsWith("M10.0,0.0 L10.0,10.0"), points(turned.path()));
        });

        on.test("svg: what is not drawn is said", () -> {
            Svg s = svg("<defs><linearGradient id='g'><stop/></linearGradient></defs><title>A > B</title><text>Hi</text><rect width='5' height='5' fill='url(#g)' clip-path='url(#c)'/>");
            check(s.problems().size() == 3 && s.shapes().size() == 1, s.problems());
            check(svg("<g id='a'/>").problems().isEmpty(), "nothing wrong");
        });

        on.test("svg: a mistake says where it is", () -> {
            for (String bad : List.of("", "<p>hi</p>", "<svg viewBox='0 0 1 1'>", "<svg viewBox='0 0 1 1'></g></svg>", "<svg/>", "<svg viewBox='0 0 1 1'><rect fill='blurple' width='1' height='1'/></svg>", "<svg viewBox='0 0 1 1'><path d='M1'/></svg>", "<svg viewBox='0 0 1 1'><rect x=5/></svg>", "<svg viewBox='0 0 1 1'")) {
                check(failure(() -> Svg.read(bad)).startsWith("line "), bad);
            }
            check(failure(() -> Svg.read("<svg viewBox='0 0 9 9'>\n\n<rect fill='blurple' width='1' height='1'/></svg>")).startsWith("line 3"), "the line");
        });

        on.test("svg: a sheet gives each piece in its place, by its name", () -> {
            Svg all = Svg.read("<svg viewBox='0 0 96 96'><g id='hair'><path id='hair.short' d='M50 2h40v10z'/><path id='hair.long' d='M2 50h40v40z' fill='#0f0'/></g><circle id='dot' cx='72' cy='72' r='4'/></svg>");
            SvgSheet sheet = new SvgSheet(all, 48);
            check(points(sheet.path("hair.short")).startsWith("M2.0,2.0 L42.0,2.0"), points(sheet.path("hair.short")));
            check(points(sheet.path("hair.long")).startsWith("M2.0,2.0"), points(sheet.path("hair.long")));
            check(points(sheet.path("dot")).startsWith("M20.0,24.0"), points(sheet.path("dot")));
            check(sheet.get("hair.long").shapes().get(0).fill() == 0xFF00FF00 && sheet.get("hair.long").width() == 48, "its colors");
            check(sheet.path("dot") == sheet.path("dot"), "it is cut once");
            check(sheet.ids().equals(new java.util.LinkedHashSet<>(List.of("hair", "hair.short", "hair.long", "dot"))), sheet.ids());
            check(failure(() -> sheet.path("beard")).contains("hair.short"), "it says what there is");
        });

        on.test("svg: on screen it keeps its shape and takes the color of the text", () -> {
            FakePlatform phone = new FakePlatform();
            phone.files.put("logo.svg", "<svg viewBox='0 0 40 20'><rect width='40' height='20' fill='currentColor' fill-opacity='.5'/></svg>".getBytes(StandardCharsets.UTF_8));
            UI ui = new UI(phone, "", false);
            ui.resize(400, 800, 0, 0);
            SvgView[] v = new SvgView[2];
            ui.start(new App() {
                @Override
                public Page start() {
                    v[0] = new SvgView("logo.svg").style("width: 100; color: #ff0000");
                    v[1] = new SvgView("logo.svg");
                    return new Screen() {{ add(new Row(v[0]), new Row(v[1])); }};
                }
            });
            ui.advance(16);
            check(v[0].w == 100 && v[0].h == 50, v[0].w + "x" + v[0].h);
            check(v[1].w == 40 && v[1].h == 20, v[1].w + "x" + v[1].h);
            List<Integer> colors = new ArrayList<>();
            Canvas c = (Canvas) java.lang.reflect.Proxy.newProxyInstance(Canvas.class.getClassLoader(), new Class<?>[] {Canvas.class}, (p, m, a) -> {
                if (m.getName().equals("fillPath")) colors.add((Integer) a[1]);
                return null;
            });
            v[0].paintContent(c);
            check(colors.equals(List.of(0x80FF0000)), colors);
            check(failure(() -> new SvgView("none.svg")).contains("none.svg"), "a file that is not there");
        });
    }
}
