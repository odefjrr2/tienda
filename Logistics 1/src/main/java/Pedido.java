import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class Pedido {
    private String id;
    private String cliente;
    private boolean clienteConHistorial;
    private Map<String, Integer> productos;
    private double monto;
    private double peso;
    private String direccion;
    private String ciudad;
    private String pais;
    private double descuento;
    private String fecha = Util.ahora();

    private Estado estado = new Pendiente();
    private EstrategiaEnvio envio;

    private List<Observador> observadores = new ArrayList<>();
    private Map<String, List<Observador>> observadoresPorEstado = new HashMap<>();

    public Pedido(String id, String cliente, boolean clienteConHistorial, Map<String, Integer> productos,
                  double monto, double peso, String direccion, String ciudad, String pais, EstrategiaEnvio envio) {
        this.id = id;
        this.cliente = cliente;
        this.clienteConHistorial = clienteConHistorial;
        this.productos = productos;
        this.monto = monto;
        this.peso = peso;
        this.direccion = direccion;
        this.ciudad = ciudad;
        this.pais = pais;
        this.envio = envio;
    }

    public void pagar() { estado.pagar(this); }
    public void preparar() { estado.preparar(this); }
    public void enviar() { estado.enviar(this); }
    public void entregar() { estado.entregar(this); }
    public void cancelar() { estado.cancelar(this); }

    public void cambiarEstado(Estado nuevo) {
        String anterior = estado.nombre();
        estado = nuevo;
        notificar(anterior, nuevo.nombre());
    }

    public void cambiarEnvio(EstrategiaEnvio nueva) { estado.cambiarEnvio(this, nueva); }
    public void setEnvio(EstrategiaEnvio nueva) { this.envio = nueva; }

    public double costoEnvio() { return envio.calcularCosto(this); }

    public double montoDescuento() { return monto * descuento / 100; }

    public double total() {
        return monto - montoDescuento() + costoEnvio();
    }

    public void aplicarDescuento(double porcentaje) {
        estado.permitirCambios();
        if (porcentaje < 0 || porcentaje > 100) {
            throw new PedidoException("El descuento debe estar entre 0 y 100");
        }
        descuento = porcentaje;
    }

    public void cambiarDireccion(String nuevaDireccion) {
        estado.permitirCambios();
        direccion = nuevaDireccion;
    }

    public void agregarObservador(Observador o) {
        observadores.add(o);
    }

    public void agregarObservador(String estadoNuevo, Observador o) {
        observadoresPorEstado.computeIfAbsent(estadoNuevo, k -> new ArrayList<>()).add(o);
    }

    private void notificar(String anterior, String nuevo) {
        for (Observador o : observadores) {
            o.actualizar(this, anterior, nuevo);
        }
        for (Observador o : observadoresPorEstado.getOrDefault(nuevo, new ArrayList<>())) {
            o.actualizar(this, anterior, nuevo);
        }
    }

    public String getId() { return id; }
    public String getCliente() { return cliente; }
    public boolean isClienteConHistorial() { return clienteConHistorial; }
    public Map<String, Integer> getProductos() { return productos; }
    public double getMonto() { return monto; }
    public double getPeso() { return peso; }
    public String getDireccion() { return direccion; }
    public String getCiudad() { return ciudad; }
    public String getPais() { return pais; }
    public double getDescuento() { return descuento; }
    public String getFecha() { return fecha; }
    public Estado getEstado() { return estado; }
    public EstrategiaEnvio getEnvio() { return envio; }
}

class PedidoException extends RuntimeException {
    public PedidoException(String mensaje) {
        super(mensaje);
    }
}
