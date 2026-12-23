package app;

import roboj.testing.AppTester;

class HomeTest {
    void counts() {
        var app = new AppTester(new Main());
        app.tap("Sumar");
        app.tap("Sumar");
        assert app.shows("2");
    }
}
