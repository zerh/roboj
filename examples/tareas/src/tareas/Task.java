package tareas;

public record Task(int id, String title, boolean done) {
    Task toggled() {
        return new Task(id, title, !done);
    }

    Task renamed(String next) {
        return new Task(id, next, done);
    }
}
