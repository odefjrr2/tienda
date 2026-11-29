import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PruebasTest {

    private Pedido nuevoPedido(EstrategiaEnvio envio) {
        Map<String, Integer> productos = new HashMap<>();
        productos.put("garrafon", 2);
        return new Pedido("PED-T", "Pepito", true, productos, 109000, 42,
                "Cra 28 # 30-15", "Palmira", "Colombia", envio);
    }

    // ---------- State ----------

    @Test
    void flujoCompletoDelPedido() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        assertEquals("Pendiente", p.getEstado().nombre());
        p.pagar();
        assertEquals("Pagado", p.getEstado().nombre());
        p.preparar();
        assertEquals("EnPreparacion", p.getEstado().nombre());
        p.enviar();
        assertEquals("Enviado", p.getEstado().nombre());
        p.entregar();
        assertEquals("Entregado", p.getEstado().nombre());
    }

    @Test
    void noSePuedePrepararSinPagar() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        assertThrows(PedidoException.class, p::preparar);
        assertEquals("Pendiente", p.getEstado().nombre());
    }

    @Test
    void sePuedeCancelarAntesDelEnvio() {
        Pedido a = nuevoPedido(new EnvioEstandar());
        a.cancelar();
        assertEquals("Cancelado", a.getEstado().nombre());

        Pedido b = nuevoPedido(new EnvioEstandar());
        b.pagar();
        b.cancelar();
        assertEquals("Cancelado", b.getEstado().nombre());

        Pedido c = nuevoPedido(new EnvioEstandar());
        c.pagar();
        c.preparar();
        c.cancelar();
        assertEquals("Cancelado", c.getEstado().nombre());
    }

    @Test
    void noSePuedeCancelarUnPedidoEnviado() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        p.pagar();
        p.preparar();
        p.enviar();
        assertThrows(PedidoException.class, p::cancelar);
        assertEquals("Enviado", p.getEstado().nombre());
    }

    @Test
    void entregadoEsEstadoFinal() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        p.pagar();
        p.preparar();
        p.enviar();
        p.entregar();
        assertThrows(PedidoException.class, p::pagar);
        assertThrows(PedidoException.class, p::cancelar);
        assertThrows(PedidoException.class, p::entregar);
        assertThrows(PedidoException.class, () -> p.aplicarDescuento(10));
    }

    // ---------- Strategy ----------

    @Test
    void costosDeCadaEnvio() {
        assertEquals(8000 + 1500 * 42, nuevoPedido(new EnvioEstandar()).costoEnvio(), 0.01);
        assertEquals(8000 * 1.8 + 6000, nuevoPedido(new EnvioExpress()).costoEnvio(), 0.01);
        assertEquals(0, nuevoPedido(new RetiroEnPunto()).costoEnvio(), 0.01);
    }

    @Test
    void envioInternacionalUsaZonaYArancel() {
        Pedido p = new Pedido("PED-I", "Pepito", true, new HashMap<>(), 100000, 5,
                "Calle 1", "Madrid", "España", new EnvioInternacional());
        assertEquals(90000 + 100000 * 0.12, p.costoEnvio(), 0.01);
    }

    @Test
    void cadaEnvioTieneTiempoEstimado() {
        assertEquals(5, new EnvioEstandar().diasEstimados());
        assertEquals(2, new EnvioExpress().diasEstimados());
        assertEquals(12, new EnvioInternacional().diasEstimados());
        assertEquals(1, new RetiroEnPunto().diasEstimados());
    }

    @Test
    void cambiarEnvioRecalculaElTotal() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        assertEquals(109000 + 71000, p.total(), 0.01);
        p.cambiarEnvio(new EnvioExpress());
        assertEquals(109000 + 20400, p.total(), 0.01);
    }

    @Test
    void noSePuedeCambiarEnvioDespuesDePagar() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        p.pagar();
        assertThrows(PedidoException.class, () -> p.cambiarEnvio(new EnvioExpress()));
    }

    @Test
    void nuevaEstrategiaSinModificarCodigo() {
        EstrategiaEnvio dron = new EstrategiaEnvio() {
            public String nombre() { return "Dron"; }
            public double calcularCosto(Pedido p) { return 25000; }
            public int diasEstimados() { return 1; }
        };
        Pedido p = nuevoPedido(new EnvioEstandar());
        p.cambiarEnvio(dron);
        assertEquals(109000 + 25000, p.total(), 0.01);
    }

    // ---------- Observer ----------

    @Test
    void auditoriaGuardaCadaCambio() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        AuditoriaLogger auditoria = new AuditoriaLogger();
        p.agregarObservador(auditoria);
        p.pagar();
        p.preparar();
        assertEquals(2, auditoria.getHistorial().size());
        assertEquals("Pendiente", auditoria.getHistorial().get(0)[2]);
        assertEquals("Pagado", auditoria.getHistorial().get(0)[3]);
    }

    @Test
    void bodegaSoloSeActivaAlPagar() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        BodegaListener bodega = new BodegaListener();
        p.agregarObservador("Pagado", bodega);
        p.pagar();
        p.preparar();
        p.enviar();
        assertEquals(1, bodega.getOrdenes().size());
    }

    @Test
    void clienteRecibeUnMensajePorCadaCambio() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        ClienteNotificador notificador = new ClienteNotificador();
        p.agregarObservador(notificador);
        p.pagar();
        p.cancelar();
        assertEquals(2, notificador.getMensajes().size());
    }

    @Test
    void unaTransicionInvalidaNoGeneraEventos() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        AuditoriaLogger auditoria = new AuditoriaLogger();
        p.agregarObservador(auditoria);
        assertThrows(PedidoException.class, p::preparar);
        assertEquals(0, auditoria.getHistorial().size());
    }

    // ---------- Command ----------

    @Test
    void descuentoSeAplicaYSeDeshace() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        Historial h = new Historial();
        h.ejecutar(new DescuentoCommand(p, 10));
        assertEquals(109000 * 0.9 + 71000, p.total(), 0.01);
        assertTrue(h.deshacerUltimo());
        assertEquals(180000, p.total(), 0.01);
        assertFalse(h.deshacerUltimo());
    }

    @Test
    void direccionSeCambiaYSeDeshace() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        Historial h = new Historial();
        h.ejecutar(new DireccionCommand(p, "Calle 5 # 38-20"));
        assertEquals("Calle 5 # 38-20", p.getDireccion());
        h.deshacerUltimo();
        assertEquals("Cra 28 # 30-15", p.getDireccion());
    }

    @Test
    void noSePuedenHacerCambiosDespuesDelEnvio() {
        Pedido p = nuevoPedido(new EnvioEstandar());
        p.pagar();
        p.preparar();
        p.enviar();
        Historial h = new Historial();
        assertThrows(PedidoException.class, () -> h.ejecutar(new DescuentoCommand(p, 10)));
        assertEquals(0, h.getRegistro().size());
    }

    // ---------- Chain of Responsibility ----------

    private Validador cadena;

    @BeforeEach
    void armarCadena() {
        cadena = new ValidadorStock(new Inventario());
        cadena.setSiguiente(new ValidadorFraude(2000000))
              .setSiguiente(new ValidadorCobertura(Set.of("cali", "palmira")));
    }

    private Pedido pedidoParaCadena(boolean historial, String producto, int cantidad, double monto, String ciudad) {
        return new Pedido("PED-C", "Cliente", historial, Map.of(producto, cantidad), monto, 10,
                "Calle 1", ciudad, "Colombia", new EnvioEstandar());
    }

    @Test
    void pedidoValidoPasaTodaLaCadena() {
        assertDoesNotThrow(() -> cadena.validar(pedidoParaCadena(true, "garrafon", 2, 24000, "Cali")));
    }

    @Test
    void rechazaPorStock() {
        RechazoException e = assertThrows(RechazoException.class,
                () -> cadena.validar(pedidoParaCadena(true, "dispensador", 11, 1980000, "Cali")));
        assertEquals("ValidadorStock", e.getValidador());
        assertTrue(e.getMotivo().contains("pidió 11, hay 10"));
    }

    @Test
    void rechazaPorFraudeSoloSinHistorial() {
        RechazoException e = assertThrows(RechazoException.class,
                () -> cadena.validar(pedidoParaCadena(false, "planta", 1, 2500000, "Cali")));
        assertEquals("ValidadorFraude", e.getValidador());
        assertDoesNotThrow(() -> cadena.validar(pedidoParaCadena(true, "planta", 1, 2500000, "Cali")));
    }

    @Test
    void rechazaPorCobertura() {
        RechazoException e = assertThrows(RechazoException.class,
                () -> cadena.validar(pedidoParaCadena(true, "garrafon", 1, 12000, "Leticia")));
        assertEquals("ValidadorCobertura", e.getValidador());
        assertTrue(e.getMotivo().contains("Leticia"));
    }

    @Test
    void laCadenaSeDetieneEnElPrimerRechazo() {
        RechazoException e = assertThrows(RechazoException.class,
                () -> cadena.validar(pedidoParaCadena(true, "dispensador", 50, 9000000, "Leticia")));
        assertEquals("ValidadorStock", e.getValidador());
    }

    // ---------- Integración (Tienda) ----------

    private Map<String, Integer> items(String id, int cantidad) {
        Map<String, Integer> items = new HashMap<>();
        items.put(id, cantidad);
        return items;
    }

    @Test
    void tiendaRegistraElMotivoDelRechazo() {
        Tienda tienda = new Tienda();
        assertThrows(RechazoException.class,
                () -> tienda.crearPedido("Pepito", "Calle 9", "Leticia", "Colombia", "estandar", items("garrafon", 1)));
        assertEquals(1, tienda.getRechazados().size());
        assertEquals("ValidadorCobertura", tienda.getRechazados().get(0)[2]);
        assertEquals(0, tienda.getPedidos().size());
    }

    @Test
    void clienteNuevoGanaHistorialConSuPrimerPedido() {
        Tienda tienda = new Tienda();
        assertThrows(RechazoException.class,
                () -> tienda.crearPedido("Ana", "Av 1", "Cali", "Colombia", "estandar", items("planta", 1)));
        tienda.crearPedido("Ana", "Av 1", "Cali", "Colombia", "estandar", items("garrafon", 1));
        assertDoesNotThrow(() ->
                tienda.crearPedido("Ana", "Av 1", "Cali", "Colombia", "estandar", items("planta", 1)));
    }

    @Test
    void cancelarUnPedidoDevuelveElStock() {
        Tienda tienda = new Tienda();
        Pedido p = tienda.crearPedido("Pepito", "Av 1", "Cali", "Colombia", "estandar", items("planta", 2));
        assertEquals(1, tienda.getInventario().disponible("planta"));
        tienda.ejecutarAccion(p.getId(), "cancelar", new HashMap<>());
        assertEquals(3, tienda.getInventario().disponible("planta"));
    }

    @Test
    void tiendaEjecutaAccionesYRechazaLasInvalidas() {
        Tienda tienda = new Tienda();
        Pedido p = tienda.crearPedido("Pepito", "Av 1", "Cali", "Colombia", "estandar", items("garrafon", 1));
        assertThrows(PedidoException.class, () -> tienda.ejecutarAccion(p.getId(), "preparar", new HashMap<>()));
        assertThrows(PedidoException.class, () -> tienda.ejecutarAccion(p.getId(), "volar", new HashMap<>()));
        tienda.ejecutarAccion(p.getId(), "pagar", new HashMap<>());
        assertEquals("Pagado", p.getEstado().nombre());
    }

    // ---------- Regla de oro ----------

    @Test
    void sinSwitchNiElseEnEstadosEnviosNiPedido() throws Exception {
        for (String archivo : new String[] {"Estados.java", "Envios.java", "Pedido.java", "Tienda.java"}) {
            String codigo = Files.readString(Path.of("src/main/java", archivo));
            assertFalse(codigo.contains("switch"), archivo + " tiene switch");
            assertFalse(codigo.contains("else"), archivo + " tiene else");
        }
    }
}
