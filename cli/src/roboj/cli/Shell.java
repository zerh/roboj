package roboj.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/** Runs other programs of the computer. */
interface Shell {
    record Result(int code, String text) {
        boolean ok() {
            return code == 0;
        }
    }

    /** Waits for it to end. {@code show} also writes what it says while it runs. */
    Result run(Path dir, Map<String, String> environment, boolean show, List<String> command) throws IOException, InterruptedException;

    default Result ask(String... command) throws IOException, InterruptedException {
        return run(Path.of("."), Map.of(), false, List.of(command));
    }

    /** That of this computer. A program that does not exist is a result too. */
    Shell REAL = (dir, environment, show, command) -> {
        ProcessBuilder b = new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).redirectInput(ProcessBuilder.Redirect.INHERIT);
        b.environment().put("JAVA_HOME", System.getProperty("java.home"));
        b.environment().putAll(environment);
        Process p;
        try {
            p = b.start();
        } catch (IOException e) {
            return new Result(127, e.getMessage());
        }
        StringBuilder all = new StringBuilder();
        try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                if (show) System.out.println(line);
                all.append(line).append('\n');
            }
        }
        return new Result(p.waitFor(), all.toString());
    };
}
