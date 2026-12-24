package roboj.ui;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.function.Supplier;
import roboj.platform.Words;
import roboj.signal.Signal;

/** Time field. It uses 12 or 24 hours depending on the phone's language and country. */
public class TimePicker extends Fluent<TimePicker> {
    private String placeholder;
    private Signal<LocalTime> value = Signal.signal(null);
    private int every = 5;

    public TimePicker(String placeholder) {
        this.placeholder = placeholder;
        tap = this::openClock;
    }

    /** A hint that changes with the signals it reads, such as the language. */
    public TimePicker(Supplier<String> placeholder) {
        this("");
        bind(() -> {
            this.placeholder = placeholder.get();
            repaint();
        });
    }

    public TimePicker bind(Signal<LocalTime> signal) {
        value = signal;
        bind(() -> {
            signal.get();
            repaint();
        });
        return this;
    }

    /** Which minutes can be chosen: 5, unless you say 10, 15, 20, 30 or 60. */
    public TimePicker every(int minutes) {
        if (minutes < 5 || minutes > 60 || 60 % minutes != 0) throw new IllegalArgumentException("TimePicker: the minutes can be every 5, 10, 15, 20, 30 or 60");
        every = minutes;
        return this;
    }

    private static String write(LocalTime t) {
        return t.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT));
    }

    /** Whether this phone writes 1 PM, and not 13. */
    private static boolean halves() {
        return !write(LocalTime.of(13, 0)).contains("13");
    }

    private void openClock() {
        LocalTime start = value.peek() != null ? value.peek() : LocalTime.of(LocalTime.now().getHour(), 0);
        Signal<LocalTime> chosen = Signal.signal(start.withSecond(0).withNano(0));
        boolean halves = halves();
        Dialog d = new Dialog(null);
        Column all = new Column(new Text(() -> write(chosen.get())).addClass("clock-time"));
        if (halves) all.add(new Dynamic(() -> new Row(half(chosen, false), half(chosen, true)).addClass("clock-halves")));
        all.add(new Text(Words.say("Hora", "Hour")).addClass("clock-name"), new Dynamic(() -> hours(chosen, halves)));
        if (every < 60) all.add(new Text(Words.say("Minutos", "Minutes")).addClass("clock-name"), new Dynamic(() -> minutes(chosen)));
        all.add(new Row(new Button(Words.say("Cancelar", "Cancel"), d::close).addClass("secondary").grow(), new Button(Words.say("Aceptar", "OK"), () -> {
            value.set(chosen.get());
            d.close();
        }).grow()).addClass("dialog-buttons"));
        d.add(all.addClass("clock"));
        d.open();
    }

    private static Button half(Signal<LocalTime> chosen, boolean afternoon) {
        LocalTime now = chosen.get();
        boolean on = now.getHour() >= 12 == afternoon;
        Button b = new Button(DateTimeFormatter.ofPattern("a").format(LocalTime.of(afternoon ? 13 : 1, 0)), () -> chosen.set(now.withHour(now.getHour() % 12 + (afternoon ? 12 : 0))));
        return choice(b, on);
    }

    private static Component hours(Signal<LocalTime> chosen, boolean halves) {
        LocalTime now = chosen.get();
        Component[] all = new Component[halves ? 12 : 24];
        for (int i = 0; i < all.length; i++) {
            int hour = halves ? i + now.getHour() / 12 * 12 : i;
            all[i] = choice(new Button("" + (halves && i == 0 ? 12 : i), () -> chosen.set(chosen.peek().withHour(hour))), now.getHour() == hour);
        }
        return grid(all);
    }

    private Component minutes(Signal<LocalTime> chosen) {
        LocalTime now = chosen.get();
        Component[] all = new Component[60 / every];
        for (int i = 0; i < all.length; i++) {
            int minute = i * every;
            all[i] = choice(new Button(minute < 10 ? "0" + minute : "" + minute, () -> chosen.set(chosen.peek().withMinute(minute))), now.getMinute() == minute);
        }
        return grid(all);
    }

    private static Button choice(Button b, boolean on) {
        b.addClass("clock-choice").grow();
        return on ? b.addClass("clock-chosen") : b;
    }

    private static Component grid(Component[] all) {
        int columns = Math.min(6, all.length);
        Column rows = new Column();
        for (int i = 0; i < all.length; i += columns) {
            Row row = new Row();
            for (int k = i; k < Math.min(all.length, i + columns); k++) row.add(all[k]);
            rows.add(row.style("gap: 4"));
        }
        return rows.style("gap: 4");
    }

    @Override
    String typeName() {
        return "TimePicker";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 160 : availW;
        contentH = style.num(Prop.FONT_SIZE, 16) * 1.4f;
    }

    @Override
    void paintContent(Canvas c) {
        boolean empty = value.peek() == null;
        FieldLook.paint(this, c, empty ? placeholder : write(value.peek()), empty, Icon.CLOCK);
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText(), name = own.isEmpty() ? placeholder : own;
        return value.peek() == null ? name : name + ", " + write(value.peek());
    }
}
