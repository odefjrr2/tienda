import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

class Util {
    private static DateTimeFormatter formato = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static String ahora() {
        return LocalDateTime.now().format(formato);
    }
}

interface Observador {
    void actualizar(Pedido p, String estadoAnterior, String estadoNuevo);
}

class ClienteNotificador implements Observador {
    private List<String[]> mensajes = new ArrayList<>();

    public void actualizar(Pedido p, String anterior, String nuevo) {
        String texto = "Tu pedido " + p.getId() + " ahora está " + nuevo;
        mensajes.add(new String[] {Util.ahora(), p.getCliente(), p.getId(), texto});
        System.out.println("[Correo a " + p.getCliente() + "] " + texto);
    }

    public List<String[]> getMensajes() { return mensajes; }
}

class BodegaListener implements Observador {
    private List<String[]> ordenes = new ArrayList<>();

    public void actualizar(Pedido p, String anterior, String nuevo) {
        String resumen = "Alistar " + p.getProductos() + " hacia " + p.getCiudad();
        ordenes.add(new String[] {Util.ahora(), p.getId(), resumen});
        System.out.println("[Bodega] Orden de alistamiento del pedido " + p.getId());
    }

    public List<String[]> getOrdenes() { return ordenes; }
}

class AuditoriaLogger implements Observador {
    private List<String[]> historial = new ArrayList<>();

    public void actualizar(Pedido p, String anterior, String nuevo) {
        historial.add(new String[] {Util.ahora(), p.getId(), anterior, nuevo});
    }

    public List<String[]> getHistorial() { return historial; }
}

class InventarioListener implements Observador {
    private Inventario inventario;

    public InventarioListener(Inventario inventario) {
        this.inventario = inventario;
    }

    public void actualizar(Pedido p, String anterior, String nuevo) {
        inventario.devolver(p.getProductos());
        System.out.println("[Inventario] Stock devuelto por la cancelación de " + p.getId());
    }
}
