package roboj.signal;

/** Código que se vuelve a ejecutar cuando cambia algún signal que leyó. */
public final class Effect extends Reactive.Computation {
    private final Runnable body;
    private boolean disposed;

    private Effect(Runnable body) {
        this.body = body;
    }

    public static Effect of(Runnable body) {
        Effect e = new Effect(body);
        e.run();
        return e;
    }

    void run() {
        if (disposed) return;
        track(() -> {
            body.run();
            return null;
        });
    }

    @Override
    void invalidate() {
        Reactive.enqueue(this);
    }

    public void dispose() {
        disposed = true;
        unsubscribe();
    }
}
