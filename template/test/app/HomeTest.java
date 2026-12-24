package app;

import roboj.testing.AppTester;

class HomeTest {
    void counts() {
        var app = new AppTester(new Main());
        app.tap("Add one");
        app.tap("Add one");
        assert app.shows("2");
    }
}
