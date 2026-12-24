package roboj.platform;

/** The SQLite of each system. Apps use {@link roboj.data.Database}. */
public interface SqlEngine {
    /** Opens the database with that name, or creates an empty one. */
    SqlConnection open(String name);

    /** Deletes it with its auxiliary files. Nothing happens if it does not exist. */
    void delete(String name);
}
