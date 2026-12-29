package roboj.desktop;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import roboj.bluetooth.Problem;
import roboj.device.Battery;
import roboj.testing.Responses;
import roboj.ui.AppState;

/** What a person changes in the settings of a phone, and what happens around it. */
@SuppressWarnings("serial")
final class PhoneSettings extends JPanel {
    /** A choice, with the name that is shown. */
    private record Choice<T>(String name, T value) {
        @Override
        public String toString() {
            return name;
        }
    }

    private final JPanel rows = new JPanel(new GridBagLayout());
    private final List<Runnable> refresh = new ArrayList<>();
    private int row;
    /** True while the controls are changed by this panel and not by a hand. */
    private boolean writing;

    PhoneSettings(Phone phone, Locale computer) {
        super(new BorderLayout());
        setBorder(new EmptyBorder(4, 14, 14, 16));
        Conditions c = phone.conditions;

        title("Phone");
        field("Color", combo(List.of(Skin.values()), phone::setSkin));
        field("Language", combo(languages(phone.project, computer), l -> phone.setLanguage(l.value)));
        List<Choice<Float>> sizes = List.of(new Choice<>("Small", 0.85f), new Choice<>("Normal", 1f), new Choice<>("Large", 1.3f), new Choice<>("Very large", 1.6f), new Choice<>("The largest", 2f));
        JComboBox<Choice<Float>> size = combo(sizes, s -> phone.setTextScale(s.value));
        select(size, sizes.get(1));
        field("Text size", size);

        title("App");
        List<Choice<AppState>> states = List.of(new Choice<>("On screen", AppState.ACTIVE), new Choice<>("Covered", AppState.COVERED), new Choice<>("In the background", AppState.HIDDEN));
        JComboBox<Choice<AppState>> state = combo(states, s -> c.state(s.value));
        refresh.add(() -> select(state, states.get(c.state().ordinal())));
        field("State", state);
        JTextField link = new JTextField(16);
        link.setToolTipText("As if it were tapped in a web page. Write it and press Enter");
        link.addActionListener(e -> phone.open(link.getText().strip()));
        field("Open a link", link);

        title("Internet");
        JComboBox<SimulatedNetwork.Speed> speed = combo(List.of(SimulatedNetwork.Speed.values()), s -> {
            c.network.speed(s);
            phone.repaint();
        });
        field("Connection", speed);

        JCheckBox fake = new JCheckBox(Responses.FILE, phone.servers.on());
        fake.setToolTipText("The answers that you write there, instead of those of the internet");
        fake.addActionListener(e -> phone.servers.on(fake.isSelected()));
        field("Fake answers", fake);
        field("", opens("Edit them", phone.servers::edit, Responses.FILE, phone));

        title("Battery");
        JSlider level = new JSlider(0, 100, c.battery().percent());
        JCheckBox charging = new JCheckBox("Charging", c.battery().charging());
        level.addChangeListener(e -> c.battery(new Battery.Charge(level.getValue(), charging.isSelected())));
        charging.addActionListener(e -> c.battery(new Battery.Charge(level.getValue(), charging.isSelected())));
        field("Level", level);
        field("", charging);
        c.onChange(phone::repaint);

        title("Bluetooth");
        List<Choice<Problem>> radio = List.of(new Choice<>("On", null), new Choice<>("Off", Problem.OFF), new Choice<>("Not allowed", Problem.DENIED));
        field("State", combo(radio, r -> SimulatedRadio.turn(r.value)));
        JButton far = new JButton("Lose the connection");
        far.addActionListener(e -> SimulatedRadio.lose());
        field("", far);
        field("Devices", opens("Edit them", SimulatedRadio::edit, SimulatedRadio.FILE, phone));

        title("Permissions");
        rule(c, "Camera", Conditions.CAMERA);
        rule(c, "Location", Conditions.LOCATION);
        rule(c, "Notifications", Conditions.NOTIFICATIONS);

        title("Location");
        JTextField place = new JTextField(c.place.toString(), 16);
        place.addActionListener(e -> {
            try {
                c.place.set(place.getText());
                phone.note("Location: " + c.place);
                phone.requestFocusInWindow();
            } catch (IllegalArgumentException x) {
                phone.note(x.getMessage());
            }
        });
        refresh.add(() -> {
            if (!place.isFocusOwner()) place.setText(c.place.toString());
        });
        field("Place", place);
        hint("<html>Latitude and longitude. While the app follows the location, the arrow keys move the phone 10 meters, and 100 with Shift.</html>");

        c.onChange(() -> refresh.forEach(Runnable::run));
        add(rows, BorderLayout.NORTH);
    }

    private interface Written {
        Path file() throws IOException;
    }

    /** A button for a file of the project. */
    private static JButton opens(String text, Written written, String name, Phone phone) {
        JButton b = new JButton(text);
        b.addActionListener(e -> {
            try {
                Desktop.getDesktop().open(written.file().toFile());
            } catch (IOException | UnsupportedOperationException x) {
                phone.note("Write them in " + name + ", beside roboj.properties");
            }
        });
        return b;
    }

    private void rule(Conditions c, String name, String permission) {
        JComboBox<Conditions.Rule> box = combo(List.of(Conditions.Rule.values()), r -> c.rule(permission, r));
        refresh.add(() -> select(box, c.rule(permission)));
        field(name, box);
    }

    private <T> void select(JComboBox<T> box, T value) {
        writing = true;
        box.setSelectedItem(value);
        writing = false;
    }

    private <T> JComboBox<T> combo(List<T> values, Consumer<T> chosen) {
        JComboBox<T> box = new JComboBox<>();
        values.forEach(box::addItem);
        box.setMaximumRowCount(14);
        box.addActionListener(e -> {
            if (!writing) chosen.accept(box.getItemAt(box.getSelectedIndex()));
        });
        return box;
    }

    private GridBagConstraints at(int column, int width, Insets margin) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridx = column;
        g.gridy = row;
        g.gridwidth = width;
        g.weightx = column == 0 && width == 1 ? 0 : 1;
        g.fill = GridBagConstraints.HORIZONTAL;
        g.insets = margin;
        return g;
    }

    private void title(String text) {
        JLabel l = new JLabel(text);
        l.setFont(l.getFont().deriveFont(java.awt.Font.BOLD));
        rows.add(l, at(0, 2, new Insets(row == 0 ? 6 : 18, 0, 4, 0)));
        row++;
    }

    private void field(String name, JComponent control) {
        JLabel l = new JLabel(name);
        l.setLabelFor(control);
        control.getAccessibleContext().setAccessibleName(name);
        rows.add(l, at(0, 1, new Insets(3, 0, 3, 14)));
        rows.add(control, at(1, 1, new Insets(3, 0, 3, 0)));
        row++;
    }

    private void hint(String text) {
        JLabel l = new JLabel(text);
        l.putClientProperty("FlatLaf.style", "foreground: $RoboJ.muted");
        l.setPreferredSize(new java.awt.Dimension(230, 66));
        rows.add(l, at(0, 2, new Insets(4, 0, 0, 0)));
        row++;
    }

    /** That of this computer, those that the app is translated to and some common ones. */
    private static List<Choice<Locale>> languages(Project project, Locale computer) {
        Set<String> tags = new LinkedHashSet<>();
        Pattern name = Pattern.compile("(?:texts|roboj)\\.([\\w-]+)\\.properties");
        for (Path dir : List.of(project.resources(), project.dir)) {
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> files = Files.list(dir)) {
                files.map(p -> name.matcher(p.getFileName().toString())).filter(Matcher::matches).map(m -> m.group(1)).sorted().forEach(tags::add);
            } catch (IOException e) {
                // Those of below are enough.
            }
        }
        tags.addAll(List.of("en-US", "es-ES", "es-DO", "pt-BR", "fr-FR", "de-DE", "it-IT", "ja-JP"));
        List<Choice<Locale>> out = new ArrayList<>();
        out.add(new Choice<>("As this computer", computer));
        for (String tag : tags) {
            Locale l = Locale.forLanguageTag(tag);
            if (!l.getLanguage().isEmpty()) out.add(new Choice<>(l.getDisplayName(Locale.ENGLISH), l));
        }
        return out;
    }
}
