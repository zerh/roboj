package roboj.ui;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.function.Supplier;
import roboj.platform.Words;
import roboj.signal.Signal;

/** Date field with a calendar. */
public class DatePicker extends Fluent<DatePicker> {
    private String placeholder;
    private Signal<LocalDate> value = Signal.signal(null);

    public DatePicker(String placeholder) {
        this.placeholder = placeholder;
        tap = this::openCalendar;
    }

    /** A hint that changes with the signals it reads, such as the language. */
    public DatePicker(Supplier<String> placeholder) {
        this("");
        bind(() -> {
            this.placeholder = placeholder.get();
            repaint();
        });
    }

    public DatePicker bind(Signal<LocalDate> signal) {
        value = signal;
        bind(() -> {
            signal.get();
            repaint();
        });
        return this;
    }

    private void openCalendar() {
        LocalDate chosen = value.peek(), today = LocalDate.now();
        Signal<LocalDate> month = Signal.signal((chosen == null ? today : chosen).withDayOfMonth(1));
        Dialog d = new Dialog(null);
        d.add(
                new Row(
                        new Button(Icon.LEFT, () -> month.update(m -> m.minusMonths(1))).addClass("calendar-arrow").label(Words.say("Mes anterior", "Previous month")),
                        new Text(() -> monthName(month.get())).addClass("calendar-month").grow(),
                        new Button(Icon.RIGHT, () -> month.update(m -> m.plusMonths(1))).addClass("calendar-arrow").label(Words.say("Mes siguiente", "Next month"))),
                new Dynamic(() -> grid(month.get(), chosen, today, d)));
        d.open();
    }

    private Component grid(LocalDate first, LocalDate chosen, LocalDate today, Dialog d) {
        Column weeks = new Column();
        Row names = new Row();
        for (int i = 0; i < 7; i++) {
            names.add(new Text(DayOfWeek.MONDAY.plus(i).getDisplayName(TextStyle.NARROW, Locale.getDefault())).addClass("calendar-name").grow());
        }
        weeks.add(names.style("gap: 0"));
        LocalDate day = first.minusDays(first.getDayOfWeek().getValue() - 1);
        for (int week = 0; week < 6; week++) {
            Row row = new Row();
            for (int i = 0; i < 7; i++, day = day.plusDays(1)) {
                LocalDate date = day;
                boolean inside = day.getMonthValue() == first.getMonthValue();
                Button b = new Button(inside ? "" + day.getDayOfMonth() : "", () -> {
                    value.set(date);
                    d.close();
                });
                b.addClass("calendar-day").enabled(inside).grow();
                if (inside && day.equals(chosen)) b.addClass("calendar-chosen");
                else if (inside && day.equals(today)) b.addClass("calendar-today");
                row.add(b);
            }
            weeks.add(row.style("gap: 0"));
        }
        return weeks.style("gap: 2");
    }

    private static String monthName(LocalDate m) {
        String name = m.getMonth().getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault());
        return Character.toUpperCase(name.charAt(0)) + name.substring(1) + " " + m.getYear();
    }

    private String text() {
        return value.peek().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM));
    }

    @Override
    String typeName() {
        return "DatePicker";
    }

    @Override
    void measure(float availW, boolean fillW, float availH, boolean fillH) {
        contentW = availW >= INF ? 160 : availW;
        contentH = style.num(Prop.FONT_SIZE, 16) * 1.4f;
    }

    @Override
    void paintContent(Canvas c) {
        boolean empty = value.peek() == null;
        FieldLook.paint(this, c, empty ? placeholder : text(), empty, Icon.CALENDAR);
    }

    @Override
    String accessibleText() {
        String own = super.accessibleText(), name = own.isEmpty() ? placeholder : own;
        return value.peek() == null ? name : name + ", " + text();
    }
}
