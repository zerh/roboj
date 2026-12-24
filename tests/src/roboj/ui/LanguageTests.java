package roboj.ui;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import roboj.cli.TextFiles;
import roboj.signal.Signal;
import roboj.testing.AppTester;
import roboj.testing.FakePlatform;

/** The language of the app while it runs. */
final class LanguageTests {
    private LanguageTests() {}

    private static void check(boolean ok, Object about) {
        if (!ok) throw new AssertionError(about);
    }

    private static byte[] file(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private static final class Cart extends App {
        @Override
        public Page start() {
            return new Screen() {{
                title(() -> Language.say("title"));
                Signal<LocalDate> day = Signal.signal(LocalDate.of(2026, 3, 9));
                add(new Text(() -> Language.say("items", 3)), new Text(() -> Language.is("es") ? "Hola" : "Hello"),
                        new TextField(() -> Language.say("name")), new DatePicker("d").label("day").bind(day),
                        new Button("Ask", () -> Dialog.confirm("?", () -> {})));
            }};
        }
    }

    static void all(MapTests.Runner on) {
        on.test("language: changes everything at once, and is remembered", () -> {
            Locale before = Locale.getDefault();
            try {
                Locale.setDefault(Locale.US);
                FakePlatform phone = new FakePlatform();
                phone.files.put("texts.properties", file("title=Your cart\nitems={0} products\nname=Name\nonly=Only here"));
                phone.files.put("texts.es.properties", file("title=Tu carrito\nitems={0} artículos\nname=Nombre"));
                phone.files.put("texts.pt.properties", file("title=Seu carrinho"));
                phone.files.put("texts.pt-BR.properties", file("name=Nome"));
                AppTester app = new AppTester(new Cart(), phone);
                check(app.texts().containsAll(List.of("Your cart", "3 products", "Hello", "Name")) && app.shows("Mar 9"), app.texts());
                Language.set("es");
                app.settle(50);
                check(app.texts().containsAll(List.of("Tu carrito", "3 artículos", "Hola", "Nombre")) && app.shows("9 mar"), app.texts());
                check(Language.say("only").equals("Only here") && Language.say("nowhere").equals("nowhere"), Language.say("only"));
                check(Language.current().equals("es-US") && Language.is("es") && !Language.is("en"), Language.current());
                Locale.setDefault(Locale.US);
                app.settle(50);
                check(Locale.getDefault().getLanguage().equals("es"), "the phone put its own back");
                app.tap("Ask");
                check(app.shows("Cancelar"), app.texts());
                AppTester again = new AppTester(new Cart(), phone);
                check(again.shows("Tu carrito"), "it was forgotten: " + again.texts());
                Language.set("pt-BR");
                again.settle(50);
                check(again.shows("Seu carrinho") && again.shows("Nome") && again.shows("3 products"), again.texts());
                Language.followPhone();
                again.settle(50);
                check(again.shows("Your cart") && Locale.getDefault().equals(Locale.US), again.texts());
                Language.set("es");
                // Another phone, whose owner chose nothing.
                check(new AppTester(new Cart()).shows("Hello") && Locale.getDefault().equals(Locale.US), Locale.getDefault());
                try {
                    Language.set("not a language");
                    throw new AssertionError("it was accepted");
                } catch (IllegalArgumentException expected) {
                    check(Language.current().equals("en-US"), Language.current());
                }
            } finally {
                Locale.setDefault(before);
            }
        });
        on.test("language: the phone changes its own while the app was closed", () -> {
            Locale before = Locale.getDefault();
            try {
                Locale.setDefault(Locale.US);
                new AppTester(new Cart());
                Locale.setDefault(Locale.forLanguageTag("es-DO"));
                check(new AppTester(new Cart()).shows("Hola"), "it did not follow the phone");
            } finally {
                Locale.setDefault(before);
            }
        });
        on.test("check: says what is not translated", () -> {
            Path res = Files.createTempDirectory("roboj");
            Files.writeString(res.resolve("texts.es.properties"), "a=1\nc=3");
            check(TextFiles.problems(res).get(0).startsWith("res/texts.properties is missing"), TextFiles.problems(res));
            Files.writeString(res.resolve("texts.properties"), "a=1\nb=2");
            Files.writeString(res.resolve("texts.es-MX.properties"), "a=9");
            Files.writeString(res.resolve("texts.spanish.properties"), "a=9");
            check(TextFiles.problems(res).equals(List.of("res/texts.es.properties does not translate b", "res/texts.es.properties has c, which is not in texts.properties",
                    "res/texts.spanish.properties: \"spanish\" is not a language. Write it as es, or as pt-BR")), TextFiles.problems(res));
        });
    }
}
