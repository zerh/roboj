public class Moving extends Screen {
    public Moving() {
        title("{In motion|En movimiento}");
        add(new Column(
            new Row(new IconView(Icon.HEART).addClass("heart"), new Text("{A heart that beats|Un corazón que late}").grow()).addClass("card"),
            new Row(new Row(new Row().addClass("dot"), new Row().addClass("dot", "second"), new Row().addClass("dot", "third")).addClass("dots"),
                new Text("{Someone is writing|Alguien está escribiendo}").grow()).addClass("card"),
            new Row(new IconView(Icon.REFRESH).addClass("turn"), new Text("{Syncing|Sincronizando}").grow()).addClass("card"),
            new Row(new IconView(Icon.BELL).addClass("bell"), new Text("{You have a reminder|Tienes un aviso}").grow()).addClass("card"),
            new Row(new Column().addClass("bone", "circle"),
                new Column(new Column().addClass("bone", "long"), new Column().addClass("bone", "short")).addClass("bones").grow()).addClass("card")
        ).addClass("page"));
    }
}
