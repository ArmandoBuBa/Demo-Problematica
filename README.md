# Sorteos SIM — Simulador de problemática en sorteos programados

Simulador en **Java** que reproduce, a propósito, dos fallas reales de un sistema de sorteos programados, para poder **demostrarlas, analizarlas y proponer su solución**.

Incluye un backend de dominio, una **API SOAP** y dos interfaces de escritorio (Swing): una para el administrador y otra que simula la vista del cliente con cuenta regresiva.

---

## 🎯 Problemas que demuestra

| Caso | Problema | Cómo se reproduce |
|------|----------|-------------------|
| **Caso 1** | Las fechas se guardan como `LocalDateTime` **sin zona horaria**. Si el cliente está en otra zona, la cuenta regresiva no coincide con la hora real del sorteo. | El contador del cliente calcula el tiempo con su **hora local**. |
| **Caso 2** | La API permite **ejecutar un sorteo antes de su hora programada**, porque no valida la fecha. | Botón "Ejecutar ahora" en el contador. |

## 🧱 Arquitectura

```
Modulo1Admin     →  Modelo de dominio + repositorio en memoria + calendarización
SorteosSoapApi   →  API SOAP (JAX-WS) que expone el módulo 1
SoapAdmin / SoapClient → Clientes SOAP
AdminUI          →  Interfaz de escritorio para administrar sorteos
ContadorUI       →  Vista del cliente con cuenta regresiva
```

**Funciones del módulo de administración**
- Alta de clientes y de sus participantes
- Programación de sorteos en fecha y hora fija
- Programación **aleatoria dentro del mes**, con ventana horaria opcional
- Consulta de sorteos pendientes por día

**Métodos de la API SOAP**
- `ListarSorteosProximos(yyyy-MM-dd)`
- `CrearSorteo(id, clienteId, fechaISO, monto, participantesCSV)`
- `EjecutarSorteo(id)`
- `ResetDemo()`

## 🛠️ Tecnologías

Java 23 · Maven · JAX-WS (Metro, `jakarta.*`) · Swing

## ▶️ Cómo ejecutarlo

Requisitos: JDK 23 y Maven.

```bash
mvn clean package

# 1) Levantar la API SOAP (http://localhost:8080/soap/sorteos?wsdl)
mvn exec:java -Dexec.mainClass="com.demo.sorteos.SorteosSoapApi"

# 2) En otra terminal: vista del cliente (cuenta regresiva)
mvn exec:java -Dexec.mainClass="com.demo.sorteos.ContadorUI"

# 3) Opcional: panel de administración
mvn exec:java -Dexec.mainClass="com.demo.sorteos.AdminUI"
```

La API carga datos de ejemplo al iniciar: 2 clientes, 3 participantes y 3 sorteos programados en los próximos minutos.

## ✅ Solución propuesta

1. Guardar las fechas como `Instant` o `OffsetDateTime` (UTC) y convertirlas a la zona del cliente solo al mostrarlas.
2. Validar en `EjecutarSorteo` que la hora actual del servidor sea igual o posterior a la hora programada.
3. Que la cuenta regresiva use la hora del servidor y no la del dispositivo del cliente.

---

👤 **Armando Buenrostro Bautista** — Ingeniero en Desarrollo y Gestión de Software
