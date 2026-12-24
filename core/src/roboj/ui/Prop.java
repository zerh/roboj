package roboj.ui;

/** CSS properties that RoboJ understands. */
enum Prop {
    WIDTH(Kind.SIZE), HEIGHT(Kind.SIZE), MIN_WIDTH(Kind.LENGTH), MAX_WIDTH(Kind.LENGTH),
    MIN_HEIGHT(Kind.LENGTH), MAX_HEIGHT(Kind.LENGTH),
    PADDING_TOP(Kind.LENGTH), PADDING_RIGHT(Kind.LENGTH), PADDING_BOTTOM(Kind.LENGTH), PADDING_LEFT(Kind.LENGTH),
    MARGIN_TOP(Kind.LENGTH), MARGIN_RIGHT(Kind.LENGTH), MARGIN_BOTTOM(Kind.LENGTH), MARGIN_LEFT(Kind.LENGTH),
    GAP(Kind.LENGTH), FLEX_GROW(Kind.NUMBER), ALIGN_ITEMS(Kind.KEYWORD), ALIGN_SELF(Kind.KEYWORD),
    JUSTIFY_CONTENT(Kind.KEYWORD), FLEX_WRAP(Kind.KEYWORD), ASPECT_RATIO(Kind.RATIO),
    BACKGROUND_COLOR(Kind.COLOR), COLOR(Kind.COLOR), BORDER_COLOR(Kind.COLOR), BORDER_WIDTH(Kind.LENGTH),
    BORDER_RADIUS(Kind.LENGTH), BOX_SHADOW(Kind.SHADOW), OPACITY(Kind.NUMBER), TRANSFORM(Kind.TRANSFORM),
    FONT_SIZE(Kind.LENGTH), FONT_WEIGHT(Kind.WEIGHT), LINE_HEIGHT(Kind.NUMBER), TEXT_ALIGN(Kind.KEYWORD),
    TEXT_DECORATION(Kind.KEYWORD), OBJECT_FIT(Kind.KEYWORD), TRANSITION(Kind.TRANSITION), ANIMATION(Kind.ANIMATION);

    enum Kind { RATIO, LENGTH, SIZE, NUMBER, COLOR, KEYWORD, WEIGHT, SHADOW, TRANSFORM, TRANSITION, ANIMATION }

    final Kind kind;
    final String css = name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');

    Prop(Kind kind) {
        this.kind = kind;
    }

    static Prop byCss(String name) {
        for (Prop p : values()) if (p.css.equals(name)) return p;
        return null;
    }
}
