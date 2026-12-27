import module java.base;

/** Exercises the Java 25 language. Its output must be the same before and after converting it. */
public class Java25 {
    record Point(int x, int y) {}
    record All(boolean z, byte b, short s, char c, int i, long l, float f, double d, String t, int[] a, List<String> list) {}
    record Empty() {}
    record Box<T>(T value) {
        Box { Objects.requireNonNull(value); }
        static int made;
    }
    record Custom(String name) {
        @Override public String toString() { return "<" + name + ">"; }
        @Override public boolean equals(Object o) { return o instanceof Custom(var n) && n.equalsIgnoreCase(name); }
        @Override public int hashCode() { return name.toLowerCase().hashCode(); }
    }
    sealed interface Shape permits Circle, Square, Pair {}
    record Circle(double r) implements Shape {}
    record Square(double side) implements Shape {}
    record Pair(Shape a, Shape b) implements Shape {}
    enum Color { RED, GREEN { @Override String es() { return "green"; } }, BLUE; String es() { return name().toLowerCase(); } }
    sealed interface Token permits Op, Num {}
    enum Op implements Token { ADD, SUB }
    record Num(int n) implements Token {}
    interface WithSwitch { default String kind(Object o) { return switch (o) { case String s when s.length() > 2 -> "long"; case String _ -> "short"; default -> "other"; }; } }

    static class Base { final String log; Base(String s) { log = s; } }
    static class Flexible extends Base {
        final int size;
        Flexible(String raw) {
            if (raw.isBlank()) throw new IllegalArgumentException("empty");
            this.size = raw.length();
            super(raw.trim());
        }
    }

    static double area(Shape s) {
        return switch (s) {
            case Circle(var r) -> Math.PI * r * r;
            case Square(double side) when side > 100 -> -1;
            case Square(double side) -> side * side;
            case Pair(Circle(var r), Square _) -> r;
            case Pair(var a, var b) -> area(a) + area(b);
        };
    }

    static String describe(Object o) {
        return switch (o) {
            case null -> "null!";
            case Integer i when i > 10 -> "big " + i;
            case Integer i -> "int " + i;
            case Color c when c == Color.RED -> "red!";
            case Color c -> "color " + c.es();
            case int[] a -> "array " + a.length;
            case Box<?>(String s) -> "text box " + s;
            case Box<?>(var v) -> "box " + v;
            case CharSequence cs -> "text " + cs.length();
            default -> o.getClass().getSimpleName();
        };
    }

    static String token(Token t) {
        return switch (t) {
            case Op.ADD -> "+";
            case Op.SUB -> "-";
            case Num(var n) when n < 0 -> "(" + n + ")";
            case Num(var n) -> "" + n;
        };
    }

    static String color(Color c, boolean strict) {
        return switch (c) { case Color x when strict && x == Color.RED -> "R!"; case RED -> "R"; case GREEN -> "G"; case BLUE -> "B"; };
    }

    static String word(String s) {
        return switch (s) { case "uno", "dos" -> "n"; case String x when x.startsWith("t") -> "t"; case "five" -> "5"; default -> "?"; };
    }

    static String number(Integer n) {
        return switch (n) { case 1 -> "uno"; case Integer i when i > 99 -> "hundred"; case 2 -> "dos"; case Integer _ -> "?"; };
    }

    static String letter(Character c) {
        return switch (c) { case 'a' -> "A"; case Character x when x > 'm' -> "late"; case 'b' -> "B"; default -> "?"; };
    }

    public static void main(String[] args) {
        System.out.println(new Point(1, -2) + " " + new Point(1, 2).equals(new Point(1, 2)) + " " + new Point(1, 2).equals(new Point(2, 1)) + " " + new Point(3, 4).hashCode() + " " + new Point(1, 2).equals(null));
        int[] shared = {1};
        var all = new All(true, (byte) -1, (short) 300, 'ñ', 7, 1L << 40, 1.5f, Double.NaN, null, shared, List.of("a"));
        var same = new All(true, (byte) -1, (short) 300, 'ñ', 7, 1L << 40, 1.5f, Double.NaN, null, shared, List.of("a"));
        System.out.println(all.toString().replaceAll("\\[I@\\w+", "arr") + " " + all.equals(same) + " " + (all.hashCode() == same.hashCode()));
        System.out.println(new Empty() + " " + new Empty().equals(new Empty()) + " " + new Empty().hashCode());
        System.out.println(new Custom("Ana") + " " + new Custom("Ana").equals(new Custom("ANA")));
        for (Shape s : new Shape[] {new Circle(1), new Square(3), new Square(101), new Pair(new Circle(5), new Square(1)), new Pair(new Square(2), new Square(1))}) System.out.println(area(s));
        for (Object o : new Object[] {null, 5, 50, Color.RED, Color.GREEN, new int[3], new Box<>("x"), new Box<>(9), "hola", new StringBuilder("ab"), 2.5}) System.out.println(describe(o));
        for (Token t : new Token[] {Op.ADD, Op.SUB, new Num(4), new Num(-4)}) System.out.print(token(t) + " ");
        for (Color c : Color.values()) System.out.print(color(c, true) + color(c, false) + " ");
        for (String s : new String[] {"uno", "three", "five", "x"}) System.out.print(word(s) + " ");
        for (int n : new int[] {1, 2, 3, 100}) System.out.print(number(n) + " ");
        for (char c : "abz".toCharArray()) System.out.print(letter(c) + " ");
        System.out.println();
        WithSwitch w = new WithSwitch() {};
        System.out.println(w.kind("hola") + w.kind("a") + w.kind(1));
        System.out.println(new Flexible("  hola ").log + new Flexible("  hola ").size);
        try { new Flexible(" "); } catch (IllegalArgumentException e) { System.out.println(e.getMessage()); }
        try { area(null); } catch (NullPointerException e) { System.out.println("NPE"); }
        if (new Box<>(new Point(7, 8)) instanceof Box<Point>(Point(var x, _))) System.out.println(x);
        System.out.println("""
            block \
            of "text"
              indented""");
        var list = new ArrayList<>(List.of(4, 5, 6));
        list.addFirst(3); list.addLast(7);
        List<Integer> view = list;
        System.out.println(list.getFirst() + view.getLast() + " " + list.removeLast() + view.removeFirst() + " " + view);
        System.out.println(Stream.of(" a ", "", "  ", "b").filter(Predicate.not(String::isBlank)).map(String::strip).toList());
        System.out.println("ab".repeat(3) + "|" + " x ".stripLeading() + "|" + " x ".stripTrailing() + "|" + "%05d".formatted(42) + "|" + "a\nb\r\nc".lines().toList());
        System.out.println(Math.clamp(15L, 0, 10) + " " + Math.clamp(0.5, 1.0, 2.0) + " " + Optional.of("v").orElseThrow() + Optional.empty().isEmpty() + new StringBuilder().isEmpty());
        Optional.of("hay").ifPresentOrElse(System.out::println, () -> System.out.println("no"));
        System.out.println(Optional.<String>empty().or(() -> Optional.of("other")).stream().map(String::strip).toList());
        System.out.println("\u00e1b\ud83d\ude00".codePoints().mapToObj(Character::toString).toList() + Character.toString(0x1F600));
        System.out.println(java.time.LocalTime.of(13, 5).format(java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT)) + " " + java.time.LocalDate.of(2026, 12, 27).format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)));
        try { new ArrayList<String>().getFirst(); } catch (NoSuchElementException e) { System.out.println("empty"); }
        System.out.println(Stream.of(3, 1, 2).sorted(Comparator.comparing(Function.<Integer>identity()).reversed()).map(String::valueOf).collect(Collectors.joining(",")));
    }
}
