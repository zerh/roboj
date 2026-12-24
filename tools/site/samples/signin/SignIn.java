public class SignIn extends Screen {
    private final Signal<String> email = signal("");
    private final Signal<String> password = signal("");

    public SignIn() {
        add(new Column(
            new Column(new IconView(Icon.LOCK).addClass("lock")).addClass("logo"),
            new Text("{Welcome back|Hola de nuevo}").addClass("title"),
            new Text("{Sign in to go on with your orders|Entra para seguir con tus pedidos}").addClass("subtitle"),
            new TextField("{Email|Correo}").keyboard(Keyboard.EMAIL).bind(email),
            new TextField("{Password|Clave}").password().bind(password),
            new Button("{Sign in|Entrar}", () -> toast("{Hello|Hola}")).addClass("enter")
                .enabled(() -> email.get().contains("@") && password.get().length() > 3),
            new Row(new Text("{New here?|¿Eres nuevo?}").addClass("ask"), new Text("{Create an account|Crea una cuenta}").addClass("link").onTap(() -> {})).addClass("bottom")
        ).addClass("form").grow());
    }
}
