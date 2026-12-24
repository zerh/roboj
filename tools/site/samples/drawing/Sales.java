public class Sales extends Screen {
    private final ListSignal<Integer> days = listSignal(4, 7, 5, 9, 12, 8, 14);

    public Sales() {
        title("{Sales|Ventas}");
        add(new Drawing(() -> {
            List<Integer> values = days.get();
            return (canvas, w, h) -> {
                float step = w / values.size();
                for (int i = 0; i < values.size(); i++) {
                    float bar = h * values.get(i) / 14;
                    canvas.fillRoundRect(i * step + 5, h - bar, step - 10, bar, 6, 0xFF006AF5);
                }
            };
        }).addClass("chart").label("{Sales of the week|Ventas de la semana}"));
    }
}
