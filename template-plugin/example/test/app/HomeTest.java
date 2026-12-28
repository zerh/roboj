package app;

import roboj.testing.AppTester;

class HomeTest {
    void saysTheModel() {
        var app = new AppTester(new Main());
        assert app.shows("This phone is: Simulator");
    }
}
