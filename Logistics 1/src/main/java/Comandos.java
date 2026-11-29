import java.util.ArrayList;
import java.util.List;
import java.util.Stack;

interface Comando {
    void ejecutar();
    void deshacer();
    String descripcion();
}

class DescuentoCommand implements Comando {
    private Pedido pedido;
    private double porcentaje;
    private double anterior;

    public DescuentoCommand(Pedido pedido, double porcentaje) {
        this.pedido = pedido;
        this.porcentaje = porcentaje;
    }

    public void ejecutar() {
        anterior = pedido.getDescuento();
        pedido.aplicarDescuento(porcentaje);
    }

    public void deshacer() {
        pedido.aplicarDescuento(anterior);
    }

    public String descripcion() {
        return "descuento de " + porcentaje + "%";
    }
}

class DireccionCommand implements Comando {
    private Pedido pedido;
    private String nueva;
    private String anterior;

    public DireccionCommand(Pedido pedido, String nueva) {
        this.pedido = pedido;
        this.nueva = nueva;
    }

    public void ejecutar() {
        anterior = pedido.getDireccion();
        pedido.cambiarDireccion(nueva);
    }

    public void deshacer() {
        pedido.cambiarDireccion(anterior);
    }

    public String descripcion() {
        return "cambio de dirección a " + nueva;
    }
}

class Historial {
    private Stack<Comando> pila = new Stack<>();
    private List<String[]> registro = new ArrayList<>();

    public void ejecutar(Comando c) {
        c.ejecutar();
        pila.push(c);
        registro.add(new String[] {Util.ahora(), "EJECUTADO: " + c.descripcion()});
    }

    public boolean deshacerUltimo() {
        if (pila.isEmpty()) {
            return false;
        }
        Comando c = pila.peek();
        c.deshacer();
        pila.pop();
        registro.add(new String[] {Util.ahora(), "DESHECHO: " + c.descripcion()});
        return true;
    }

    public List<String[]> getRegistro() { return registro; }
}
