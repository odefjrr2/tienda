import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

class Producto {
    private String id;
    private String nombre;
    private double precio;
    private double peso;

    public Producto(String id, String nombre, double precio, double peso) {
        this.id = id;
        this.nombre = nombre;
        this.precio = precio;
        this.peso = peso;
    }

    public String getId() { return id; }
    public String getNombre() { return nombre; }
    public double getPrecio() { return precio; }
    public double getPeso() { return peso; }
}

class Inventario {
    private Map<String, Producto> productos = new LinkedHashMap<>();
    private Map<String, Integer> stock = new HashMap<>();

    public Inventario() {
        agregar(new Producto("garrafon", "Garrafón de agua 20 L", 12000, 20), 100);
        agregar(new Producto("filtro", "Filtro purificador", 85000, 2), 20);
        agregar(new Producto("dispensador", "Dispensador de agua", 180000, 8), 10);
        agregar(new Producto("planta", "Planta purificadora", 2500000, 80), 3);
    }

    private void agregar(Producto p, int cantidad) {
        productos.put(p.getId(), p);
        stock.put(p.getId(), cantidad);
    }

    public Producto producto(String id) {
        Producto p = productos.get(id);
        if (p == null) {
            throw new PedidoException("El producto '" + id + "' no existe");
        }
        return p;
    }

    public List<Producto> listar() { return new ArrayList<>(productos.values()); }

    public int disponible(String id) { return stock.getOrDefault(id, 0); }

    public void reservar(Map<String, Integer> items) {
        items.forEach((id, cantidad) -> stock.merge(id, -cantidad, Integer::sum));
    }

    public void devolver(Map<String, Integer> items) {
        items.forEach((id, cantidad) -> stock.merge(id, cantidad, Integer::sum));
    }
}

class Tienda {
    private Inventario inventario = new Inventario();
    private Map<String, Integer> clientes = new LinkedHashMap<>();
    private List<Pedido> pedidos = new ArrayList<>();
    private List<String[]> rechazados = new ArrayList<>();
    private Map<String, Historial> historiales = new HashMap<>();
    private Validador cadena;
    private int contador = 1;

    private ClienteNotificador notificador = new ClienteNotificador();
    private BodegaListener bodega = new BodegaListener();
    private AuditoriaLogger auditoria = new AuditoriaLogger();
    private InventarioListener inventarioListener = new InventarioListener(inventario);

    private Map<String, Supplier<EstrategiaEnvio>> envios = new LinkedHashMap<>();
    private Map<String, BiConsumer<Pedido, Map<String, String>>> acciones = new HashMap<>();

    public Tienda() {
        clientes.put("Pepito", 3);
        clientes.put("María", 1);

        cadena = new ValidadorStock(inventario);
        cadena.setSiguiente(new ValidadorFraude(2000000))
              .setSiguiente(new ValidadorCobertura(Set.of("cali", "palmira", "bogotá", "medellín", "jamundí",
                      "quito", "miami", "madrid", "tokio")));

        envios.put("estandar", EnvioEstandar::new);
        envios.put("express", EnvioExpress::new);
        envios.put("internacional", EnvioInternacional::new);
        envios.put("retiro", RetiroEnPunto::new);

        acciones.put("pagar", (p, d) -> p.pagar());
        acciones.put("preparar", (p, d) -> p.preparar());
        acciones.put("enviar", (p, d) -> p.enviar());
        acciones.put("entregar", (p, d) -> p.entregar());
        acciones.put("cancelar", (p, d) -> p.cancelar());
        acciones.put("envio", (p, d) -> p.cambiarEnvio(crearEnvio(d.get("valor"))));
        acciones.put("descuento", (p, d) -> historial(p).ejecutar(new DescuentoCommand(p, numero(d.get("valor")))));
        acciones.put("direccion", (p, d) -> historial(p).ejecutar(new DireccionCommand(p, d.get("valor"))));
        acciones.put("deshacer", (p, d) -> deshacer(p));
    }

    public Pedido crearPedido(String cliente, String direccion, String ciudad, String pais,
                              String envioId, Map<String, Integer> items) {
        if (cliente == null || cliente.isBlank()) {
            throw new PedidoException("Escribe el nombre del cliente");
        }
        if (items.isEmpty()) {
            throw new PedidoException("Agrega al menos un producto");
        }
        if (direccion.isBlank() || ciudad.isBlank()) {
            throw new PedidoException("La dirección y la ciudad son obligatorias");
        }

        double monto = 0;
        double peso = 0;
        for (Map.Entry<String, Integer> item : items.entrySet()) {
            Producto producto = inventario.producto(item.getKey());
            monto += producto.getPrecio() * item.getValue();
            peso += producto.getPeso() * item.getValue();
        }

        String nombre = cliente.trim();
        boolean conHistorial = clientes.getOrDefault(nombre, 0) > 0;
        Pedido nuevo = new Pedido("PED-" + contador, nombre, conHistorial, items, monto, peso,
                direccion.trim(), ciudad.trim(), pais, crearEnvio(envioId));

        try {
            cadena.validar(nuevo);
        } catch (RechazoException e) {
            rechazados.add(new String[] {Util.ahora(), nombre, e.getValidador(), e.getMotivo()});
            throw e;
        }

        contador++;
        inventario.reservar(items);
        clientes.merge(nombre, 1, Integer::sum);
        nuevo.agregarObservador(notificador);
        nuevo.agregarObservador(auditoria);
        nuevo.agregarObservador("Pagado", bodega);
        nuevo.agregarObservador("Cancelado", inventarioListener);
        pedidos.add(nuevo);
        historiales.put(nuevo.getId(), new Historial());
        return nuevo;
    }

    public void ejecutarAccion(String pedidoId, String accion, Map<String, String> datos) {
        BiConsumer<Pedido, Map<String, String>> operacion = acciones.get(accion);
        if (operacion == null) {
            throw new PedidoException("La acción '" + accion + "' no existe");
        }
        operacion.accept(buscar(pedidoId), datos);
    }

    public Pedido buscar(String id) {
        return pedidos.stream().filter(p -> p.getId().equals(id)).findFirst()
                .orElseThrow(() -> new PedidoException("El pedido " + id + " no existe"));
    }

    public EstrategiaEnvio crearEnvio(String id) {
        Supplier<EstrategiaEnvio> fabrica = envios.get(id);
        if (fabrica == null) {
            throw new PedidoException("Elige un tipo de envío válido");
        }
        return fabrica.get();
    }

    private Historial historial(Pedido p) { return historiales.get(p.getId()); }

    private void deshacer(Pedido p) {
        if (!historial(p).deshacerUltimo()) {
            throw new PedidoException("No hay cambios para deshacer en " + p.getId());
        }
    }

    private double numero(String texto) {
        try {
            return Double.parseDouble(texto);
        } catch (NumberFormatException | NullPointerException e) {
            throw new PedidoException("El descuento debe ser un número");
        }
    }

    public List<String[]> comandos() {
        List<String[]> filas = new ArrayList<>();
        historiales.forEach((id, h) -> h.getRegistro()
                .forEach(r -> filas.add(new String[] {r[0], id, r[1]})));
        filas.sort(Comparator.comparing(f -> f[0]));
        return filas;
    }

    public Inventario getInventario() { return inventario; }
    public Map<String, Integer> getClientes() { return clientes; }
    public List<Pedido> getPedidos() { return pedidos; }
    public List<String[]> getRechazados() { return rechazados; }
    public Map<String, Supplier<EstrategiaEnvio>> getEnvios() { return envios; }
    public ClienteNotificador getNotificador() { return notificador; }
    public BodegaListener getBodega() { return bodega; }
    public AuditoriaLogger getAuditoria() { return auditoria; }
}
