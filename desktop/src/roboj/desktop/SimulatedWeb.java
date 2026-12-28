package roboj.desktop;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import roboj.device.Links;
import roboj.platform.Services;
import roboj.plugin.NativeBox;
import roboj.ui.DrawnBox;
import roboj.ui.Icon;
import roboj.web.Web;

/** The simulator has no browser: it says which page goes there, and a tap opens it in that of the computer. */
public final class SimulatedWeb implements Web {
    @Override
    public Engine open(Events events, boolean listens) {
        return new Engine() {
            private String page = "";
            private byte[] text;

            @Override
            public NativeBox box() {
                return new DrawnBox(Icon.GLOBE, () -> page, this::outside);
            }

            private void outside() {
                try {
                    if (text == null) {
                        if (!page.isEmpty()) Links.open(page);
                        return;
                    }
                    // Without its images: the browser does not get to the files of the app.
                    Path copy = Files.createTempFile("page", ".html");
                    copy.toFile().deleteOnExit();
                    Links.open(Files.write(copy, text).toUri().toString());
                } catch (IOException e) {
                    Services.toast(e.getMessage());
                }
            }

            private void show(String name, byte[] content) {
                page = name;
                text = content;
                events.address(name);
            }

            @Override
            public void load(String url) {
                show(url, null);
            }

            @Override
            public void file(String name) {
                byte[] found = Services.platform().resources().read(name);
                show(name, found);
                if (found == null) events.failed("There is no " + name + " in res/");
            }

            @Override
            public void html(String written) {
                show("", written.getBytes(StandardCharsets.UTF_8));
            }

            @Override public void back() {}
            @Override public void reload() {}
            @Override public void run(String script) {}
            @Override public void close() {}
        };
    }
}
