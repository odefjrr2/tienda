import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class Servidor {
    static Tienda tienda = new Tienda();

    interface Accion {
        String ejecutar(HttpExchange ex) throws Exception;
    }

    public static void main(String[] args) throws IOException {
        HttpServer servidor = HttpServer.create(new InetSocketAddress(8080), 0);
        servidor.createContext("/", Servidor::pagina);
        servidor.createContext("/api/estado", json(ex -> estadoJson()));
        servidor.createContext("/api/crear", json(Servidor::crear));
        servidor.createContext("/api/accion/", json(Servidor::accion));
        servidor.start();
        System.out.println("Servidor listo. Abre http://localhost:8080 en el navegador");
    }

    static void pagina(HttpExchange ex) throws IOException {
        Path archivo = Path.of("web", "index.html");
        if (!ex.getRequestURI().getPath().equals("/") || !Files.exists(archivo)) {
            enviar(ex, 404, "text/plain; charset=utf-8",
                    "No se encontró web/index.html. Ejecuta el servidor desde la carpeta del proyecto.");
            return;
        }
        enviar(ex, 200, "text/html; charset=utf-8", Files.readString(archivo, StandardCharsets.UTF_8));
    }

    static HttpHandler json(Accion accion) {
        return ex -> {
            int codigo = 200;
            String respuesta;
            try {
                respuesta = accion.ejecutar(ex);
            } catch (PedidoException e) {
                codigo = 400;
                respuesta = "{\"error\":" + texto(e.getMessage()) + "}";
            } catch (Exception e) {
                codigo = 500;
                respuesta = "{\"error\":" + texto("Error interno: " + e) + "}";
            }
            enviar(ex, codigo, "application/json; charset=utf-8", respuesta);
        };
    }

    static String crear(HttpExchange ex) throws IOException {
        Map<String, String> d = formulario(ex);
        Map<String, Integer> items = new LinkedHashMap<>();
        for (String par : d.getOrDefault("items", "").split(",")) {
            String[] partes = par.split(":");
            if (partes.length == 2) {
                items.put(partes[0], Integer.parseInt(partes[1]));
            }
        }
        Pedido p = tienda.crearPedido(d.getOrDefault("cliente", ""), d.getOrDefault("direccion", ""),
                d.getOrDefault("ciudad", ""), d.getOrDefault("pais", "Colombia"), d.get("envio"), items);
        return "{\"ok\":true,\"id\":" + texto(p.getId()) + "}";
    }

    static String accion(HttpExchange ex) throws IOException {
        String ruta = ex.getRequestURI().getPath().substring("/api/accion/".length());
        String[] partes = ruta.split("/");
        if (partes.length < 2) {
            throw new PedidoException("Falta el pedido o la acción");
        }
        tienda.ejecutarAccion(partes[0], partes[1], formulario(ex));
        return "{\"ok\":true}";
    }

    static Map<String, String> formulario(HttpExchange ex) throws IOException {
        String cuerpo = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> datos = new HashMap<>();
        for (String par : cuerpo.split("&")) {
            String[] kv = par.split("=", 2);
            if (kv.length == 2) {
                datos.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8), URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
            }
        }
        return datos;
    }

    static void enviar(HttpExchange ex, int codigo, String tipo, String cuerpo) throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", tipo);
        ex.sendResponseHeaders(codigo, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    static String texto(String t) {
        return "\"" + t.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", "") + "\"";
    }

    static String dinero(double d) {
        return String.valueOf(Math.round(d));
    }

    static String filas(List<String[]> filas) {
        return filas.stream()
                .map(f -> "[" + java.util.Arrays.stream(f).map(Servidor::texto).collect(Collectors.joining(",")) + "]")
                .collect(Collectors.joining(",", "[", "]"));
    }

    static String pedidoJson(Pedido p) {
        List<String> items = new ArrayList<>();
        p.getProductos().forEach((id, cantidad) -> {
            Producto producto = tienda.getInventario().producto(id);
            items.add("{\"nombre\":" + texto(producto.getNombre()) + ",\"cantidad\":" + cantidad
                    + ",\"subtotal\":" + dinero(producto.getPrecio() * cantidad) + "}");
        });
        return "{\"id\":" + texto(p.getId())
                + ",\"cliente\":" + texto(p.getCliente())
                + ",\"fecha\":" + texto(p.getFecha())
                + ",\"estado\":" + texto(p.getEstado().nombre())
                + ",\"envio\":" + texto(p.getEnvio().nombre())
                + ",\"dias\":" + p.getEnvio().diasEstimados()
                + ",\"direccion\":" + texto(p.getDireccion())
                + ",\"ciudad\":" + texto(p.getCiudad())
                + ",\"pais\":" + texto(p.getPais())
                + ",\"descuento\":" + p.getDescuento()
                + ",\"subtotal\":" + dinero(p.getMonto())
                + ",\"montoDescuento\":" + dinero(p.montoDescuento())
                + ",\"costoEnvio\":" + dinero(p.costoEnvio())
                + ",\"total\":" + dinero(p.total())
                + ",\"items\":[" + String.join(",", items) + "]}";
    }

    static String estadoJson() {
        String productos = tienda.getInventario().listar().stream()
                .map(p -> "{\"id\":" + texto(p.getId()) + ",\"nombre\":" + texto(p.getNombre())
                        + ",\"precio\":" + dinero(p.getPrecio()) + ",\"peso\":" + p.getPeso()
                        + ",\"stock\":" + tienda.getInventario().disponible(p.getId()) + "}")
                .collect(Collectors.joining(",", "[", "]"));
        String clientes = tienda.getClientes().entrySet().stream()
                .map(c -> "{\"nombre\":" + texto(c.getKey()) + ",\"pedidos\":" + c.getValue() + "}")
                .collect(Collectors.joining(",", "[", "]"));
        String envios = tienda.getEnvios().entrySet().stream()
                .map(e -> "{\"id\":" + texto(e.getKey()) + ",\"nombre\":" + texto(e.getValue().get().nombre())
                        + ",\"dias\":" + e.getValue().get().diasEstimados() + "}")
                .collect(Collectors.joining(",", "[", "]"));
        String pedidos = tienda.getPedidos().stream().map(Servidor::pedidoJson)
                .collect(Collectors.joining(",", "[", "]"));
        return "{\"productos\":" + productos
                + ",\"clientes\":" + clientes
                + ",\"envios\":" + envios
                + ",\"pedidos\":" + pedidos
                + ",\"rechazados\":" + filas(tienda.getRechazados())
                + ",\"auditoria\":" + filas(tienda.getAuditoria().getHistorial())
                + ",\"correos\":" + filas(tienda.getNotificador().getMensajes())
                + ",\"bodega\":" + filas(tienda.getBodega().getOrdenes())
                + ",\"comandos\":" + filas(tienda.comandos()) + "}";
    }
}
