public class Listening extends Screen {
    private final Player song = Audio.open("https://example.com/slow-morning.mp3")
        .background(new NowPlaying("{Slow morning|Mañana lenta}", "Los Colibríes"));

    public Listening() {
        title("{Listening|Escuchando}");
        add(new Column(
            new Column(new IconView(Icon.MUSIC).addClass("note")).addClass("cover"),
            new Text("{Slow morning|Mañana lenta}").addClass("song"),
            new Text("Los Colibríes").addClass("artist"),
            new Slider(0, 1).bind(song.progress()).label("{Position|Posición}"),
            new Row(new Text(() -> clock(song.position().get())).addClass("time").grow(), new Text(() -> clock(song.duration().get())).addClass("time")),
            new Row(
                new Button(Icon.PREVIOUS, () -> song.seek(0)).label("{Start again|Empezar otra vez}").addClass("side"),
                new Dynamic(() -> new Button(song.playing().get() ? Icon.PAUSE : Icon.PLAY, song::toggle)
                    .label(song.playing().get() ? "{Pause|Pausar}" : "{Play|Reproducir}").addClass("play")),
                new Button(Icon.NEXT, () -> song.seek(song.position().get() + 30)).label("{30 seconds more|30 segundos más}").addClass("side")
            ).addClass("controls")
        ).addClass("page"));
    }

    protected void onUnmount() { song.close(); }

    private static String clock(double seconds) {
        int s = (int) seconds;
        return s / 60 + (s % 60 < 10 ? ":0" : ":") + s % 60;
    }
}
