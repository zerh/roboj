public class Invoices extends Screen {
    enum Status { PAID, PENDING, OVERDUE }

    public Invoices() {
        title("{Invoices|Facturas}");
        add(new Column(
            invoice("Colmado Ana", "$120", Status.PAID),
            invoice("Taller Ruiz", "$75", Status.PENDING),
            invoice("Bella Vista", "$310", Status.OVERDUE),
            invoice("Café Sol", "$48", Status.PAID)
        ).addClass("list"));
    }

    private Component invoice(String client, String amount, Status status) {
        return new Row(
            new Column(new Text(client).addClass("client"), new Text(amount).addClass("amount")).addClass("texts").grow(),
            label(status)
        ).addClass("invoice");
    }

    private Text label(Status status) {
        return switch (status) {
            case PAID -> new Text("{Paid|Pagada}").addClass("label", "paid");
            case PENDING -> new Text("{Pending|Pendiente}").addClass("label", "pending");
            case OVERDUE -> new Text("{Overdue|Vencida}").addClass("label", "overdue");
        };
    }
}
