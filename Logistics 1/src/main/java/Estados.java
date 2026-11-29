abstract class Estado {

    public abstract String nombre();

    public void pagar(Pedido p) {
        throw new PedidoException("No se puede pagar un pedido " + nombre());
    }

    public void preparar(Pedido p) {
        throw new PedidoException("No se puede preparar un pedido " + nombre());
    }

    public void enviar(Pedido p) {
        throw new PedidoException("No se puede enviar un pedido " + nombre());
    }

    public void entregar(Pedido p) {
        throw new PedidoException("No se puede entregar un pedido " + nombre());
    }

    public void cancelar(Pedido p) {
        throw new PedidoException("No se puede cancelar un pedido " + nombre());
    }

    public void cambiarEnvio(Pedido p, EstrategiaEnvio nueva) {
        throw new PedidoException("Ya no se puede cambiar el envío, el pedido está " + nombre());
    }

    public void permitirCambios() {
        throw new PedidoException("No se pueden hacer cambios, el pedido está " + nombre());
    }
}

class Pendiente extends Estado {
    public String nombre() { return "Pendiente"; }

    public void pagar(Pedido p) { p.cambiarEstado(new Pagado()); }
    public void cancelar(Pedido p) { p.cambiarEstado(new Cancelado()); }
    public void cambiarEnvio(Pedido p, EstrategiaEnvio nueva) { p.setEnvio(nueva); }
    public void permitirCambios() { }
}

class Pagado extends Estado {
    public String nombre() { return "Pagado"; }

    public void preparar(Pedido p) { p.cambiarEstado(new EnPreparacion()); }
    public void cancelar(Pedido p) { p.cambiarEstado(new Cancelado()); }
    public void permitirCambios() { }
}

class EnPreparacion extends Estado {
    public String nombre() { return "EnPreparacion"; }

    public void enviar(Pedido p) { p.cambiarEstado(new Enviado()); }
    public void cancelar(Pedido p) { p.cambiarEstado(new Cancelado()); }
    public void permitirCambios() { }
}

class Enviado extends Estado {
    public String nombre() { return "Enviado"; }

    public void entregar(Pedido p) { p.cambiarEstado(new Entregado()); }

    public void cancelar(Pedido p) {
        throw new PedidoException("No se puede cancelar: el pedido ya fue enviado");
    }
}

class Entregado extends Estado {
    public String nombre() { return "Entregado"; }
}

class Cancelado extends Estado {
    public String nombre() { return "Cancelado"; }
}
