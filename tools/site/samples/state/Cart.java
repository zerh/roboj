public class Cart extends Screen {
    private final Signal<Integer> coffees = signal(2);
    private final Signal<Integer> juices = signal(1);
    private final Signal<Boolean> delivery = signal(true);
    private final Computed<Integer> total = computed(() ->
        coffees.get() * 4 + juices.get() * 3 + (delivery.get() ? 2 : 0));

    public Cart() {
        title("{Your order|Tu pedido}");
        add(
            new Line("{Coffee|Café}", coffees),
            new Line("{Juice|Jugo}", juices),
            new Switch("{Delivery|A domicilio}").bind(delivery),
            new Button(() -> "{Pay|Pagar} $" + total.get(), () -> toast("{Paid|Pagado}"))
        );
    }
}

class Line extends Row {
    Line(String name, Signal<Integer> count) {
        add(
            new Text(name).grow(),
            new Button(Icon.MINUS, () -> count.update(n -> n - 1))
                .addClass("step").enabled(() -> count.get() > 0),
            new Text(() -> "" + count.get()).addClass("count"),
            new Button(Icon.PLUS, () -> count.update(n -> n + 1)).addClass("step")
        );
        addClass("line");
    }
}
