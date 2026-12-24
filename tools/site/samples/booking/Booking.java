public class Booking extends Screen {
    private final Signal<LocalDate> day = signal(LocalDate.of(2027, 1, 15));
    private final Signal<LocalTime> time = signal(LocalTime.of(19, 30));
    private final Signal<Integer> people = signal(4), from = signal(20), to = signal(60);

    public Booking() {
        title("{Book a table|Reservar mesa}");
        add(new Column(
            field("{Day|Día}", new DatePicker("{Day|Día}").bind(day)),
            field("{Time|Hora}", new TimePicker("{Time|Hora}").every(15).bind(time)),
            field("{People|Personas}", new Slider(1, 12).bindWhole(people).show(v -> "" + (int) v)),
            field("{Price per person|Precio por persona}", new Slider(0, 100).step(5).bindWhole(from, to).show(v -> "$" + (int) v)),
            new Button(() -> "{Book for|Reservar para} " + people.get(), () -> toast("{Booked|Reservado}")).addClass("book")
        ).addClass("page"));
    }

    private Component field(String name, Component input) {
        return new Column(new Text(name).addClass("name"), input).addClass("field");
    }
}
