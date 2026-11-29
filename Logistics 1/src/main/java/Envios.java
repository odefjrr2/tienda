import java.util.HashMap;
import java.util.Map;

interface EstrategiaEnvio {
    String nombre();
    double calcularCosto(Pedido p);
    int diasEstimados();
}

class EnvioEstandar implements EstrategiaEnvio {
    public String nombre() { return "Estándar"; }

    public double calcularCosto(Pedido p) {
        return 8000 + 1500 * p.getPeso();
    }

    public int diasEstimados() { return 5; }
}

class EnvioExpress implements EstrategiaEnvio {
    public String nombre() { return "Express"; }

    public double calcularCosto(Pedido p) {
        return 8000 * 1.8 + 6000;
    }

    public int diasEstimados() { return 2; }
}

class EnvioInternacional implements EstrategiaEnvio {
    private Map<String, Double> zonas = new HashMap<>();

    public EnvioInternacional() {
        zonas.put("Estados Unidos", 45000.0);
        zonas.put("Ecuador", 45000.0);
        zonas.put("España", 90000.0);
        zonas.put("Japón", 120000.0);
    }

    public String nombre() { return "Internacional"; }

    public double calcularCosto(Pedido p) {
        double tarifaZona = zonas.getOrDefault(p.getPais(), 150000.0);
        return tarifaZona + p.getMonto() * 0.12;
    }

    public int diasEstimados() { return 12; }
}

class RetiroEnPunto implements EstrategiaEnvio {
    public String nombre() { return "Retiro en punto"; }

    public double calcularCosto(Pedido p) {
        return 0;
    }

    public int diasEstimados() { return 1; }
}
