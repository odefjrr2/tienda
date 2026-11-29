# UNIAJC Logistics

Proyecto de Ingeniería de Software II. Motor de pedidos en Java con una página web, usando
Chain of Responsibility, State, Strategy, Observer y Command.

## Cómo ejecutarlo en VS Code
1. Abrir esta carpeta en VS Code (con "Extension Pack for Java").
2. Abrir `src/main/java/Servidor.java` y dar clic en **Run**.
3. Abrir http://localhost:8080 en el navegador.

Por terminal (solo JDK 17 o superior), desde esta carpeta:
```
javac -encoding UTF-8 -d out src/main/java/*.java
java -cp out Servidor
```

## Pruebas
Panel **Testing** de VS Code, o `mvn test` si tienes Maven.

## Estructura
- `src/main/java`: Estados.java (State), Envios.java (Strategy), Observadores.java (Observer),
  Validacion.java (Chain), Comandos.java (Command), Pedido.java, Tienda.java y Servidor.java
- `src/test/java/PruebasTest.java`: pruebas unitarias
- `web/index.html`: la página
- `docs/`: diagramas UML e informe
