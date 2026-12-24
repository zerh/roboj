package roboj.ui;

/** Content that scrolls when it does not fit. Takes the free space. */
public class ScrollView extends Scroller<ScrollView> {
    private final Component content;

    public ScrollView(Component... items) {
        content = items.length == 1 ? items[0] : new Column(items);
        addChild(0, content);
        grow();
    }

    @Override
    String typeName() {
        return "ScrollView";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        content.layout(availW, fillW, INF, false);
        content.x = insetX();
        content.y = insetY();
        contentHeight = content.h;
        contentW = content.w;
        contentH = content.h;
    }
}
