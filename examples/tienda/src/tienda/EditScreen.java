package tienda;

import static roboj.signal.Signal.signal;

import java.util.List;
import roboj.device.Camera;
import roboj.device.Gallery;
import roboj.device.Photo;
import roboj.device.Storage;
import roboj.signal.Signal;
import roboj.ui.*;

/** Crea o edita un producto. */
public class EditScreen extends Screen {
    private final Signal<String> name = signal("");
    private final Signal<String> category = signal(null);
    private final Signal<String> notes = signal("");
    private final Signal<Photo> photo = signal(null);

    public EditScreen(Product product) {
        title(product == null ? "Nuevo producto" : "Producto");
        if (product != null) {
            name.set(product.name());
            category.set(product.category());
            notes.set(product.notes());
            byte[] saved = Storage.read(product.photoKey());
            if (saved != null) photo.set(new Photo(saved));
        }
        Column form = new Column(
            new Image(photo, "Foto del producto").addClass("photo").visible(() -> photo.get() != null, Motion.FADE),
            new Button(Icon.CAMERA, "Agregar foto", this::addPhoto).addClass("secondary"),
            new TextField("Nombre").bind(name),
            new Select<>("Categoría", Store.CATEGORIES).bind(category),
            new TextArea("Notas").bind(notes),
            new Button("Guardar", () -> save(product)).enabled(() -> !name.get().isBlank() && category.get() != null)
        );
        if (product != null) form.add(new Button("Eliminar", () -> delete(product)).addClass("danger"));
        add(new ScrollView(form.addClass("page")));
    }

    private void addPhoto() {
        Dialog.choose("Foto", List.of("Tomar foto", "Elegir de la galería"), option -> {
            if (option.startsWith("Tomar")) Camera.takePhoto(photo::set);
            else Gallery.pickPhoto(photo::set);
        });
    }

    private void save(Product old) {
        Product p = new Product(old == null ? Store.nextId() : old.id(), name.get().strip(), category.get(), old == null ? 1 : old.stock(), notes.get());
        if (photo.get() != null) Storage.write(p.photoKey(), photo.get().data());
        Store.save(p);
        back();
    }

    private void delete(Product p) {
        Dialog.confirm("¿Eliminar " + p.name() + "?", () -> {
            Store.products.remove(p);
            Storage.remove(p.photoKey());
            back();
        });
    }
}
