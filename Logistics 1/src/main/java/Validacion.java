import java.util.Map;
import java.util.Set;

class RechazoException extends PedidoException {
    private String validador;
    private String motivo;

    public RechazoException(String validador, String motivo) {
        super("Pedido rechazado por " + validador + ": " + motivo);
        this.validador = validador;
        this.motivo = motivo;
    }

    public String getValidador() { return validador; }
    public String getMotivo() { return motivo; }
}

abstract class Validador {
    private Validador siguiente;

    public Validador setSiguiente(Validador siguiente) {
        this.siguiente = siguiente;
        return siguiente;
    }

    public void validar(Pedido p) {
        revisar(p);
        if (siguiente != null) {
            siguiente.validar(p);
        }
    }

    protected void rechazar(String motivo) {
        throw new RechazoException(getClass().getSimpleName(), motivo);
    }

    protected abstract void revisar(Pedido p);
}

class ValidadorStock extends Validador {
    private Inventario inventario;

    public ValidadorStock(Inventario inventario) {
        this.inventario = inventario;
    }

    protected void revisar(Pedido p) {
        for (Map.Entry<String, Integer> item : p.getProductos().entrySet()) {
            int disponible = inventario.disponible(item.getKey());
            if (disponible < item.getValue()) {
                rechazar("stock insuficiente de '" + inventario.producto(item.getKey()).getNombre()
                        + "' (pidió " + item.getValue() + ", hay " + disponible + ")");
            }
        }
    }
}

class ValidadorFraude extends Validador {
    private double umbral;

    public ValidadorFraude(double umbral) {
        this.umbral = umbral;
    }

    protected void revisar(Pedido p) {
        if (p.getMonto() > umbral && !p.isClienteConHistorial()) {
            rechazar("el monto $" + Math.round(p.getMonto()) + " supera el umbral de $" + Math.round(umbral)
                    + " y el cliente " + p.getCliente() + " no tiene historial");
        }
    }
}

class ValidadorCobertura extends Validador {
    private Set<String> ciudades;

    public ValidadorCobertura(Set<String> ciudades) {
        this.ciudades = ciudades;
    }

    protected void revisar(Pedido p) {
        if (!ciudades.contains(p.getCiudad().toLowerCase())) {
            rechazar("no hay ruta logística hacia " + p.getCiudad());
        }
    }
}
