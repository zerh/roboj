package roboj.platform;

/** Edición de texto con el control nativo, colocado sobre el campo dibujado. */
public interface TextInput {
    /** Falso si la plataforma no tiene uno: RoboJ dibuja el cursor y recibe las teclas. */
    boolean begin(Editable field);

    /** El campo cambió de lugar o de contenido. */
    void update(Editable field);

    void end();
}
