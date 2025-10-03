package com.demo.sorteos;

import jakarta.jws.WebMethod;
import jakarta.jws.WebService;
import jakarta.xml.ws.Endpoint;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * MÓDULO 2 — API SOAP
 *
 * Expone:
 *   - ListarSorteosProximos(yyyy-MM-dd): List<String>
 *   - CrearSorteo(id, clienteId, fechaISO, monto, participantesCSV): String
 *   - EjecutarSorteo(id): String  (NO valida hora programada -> mantiene Caso 2)
 *   - ResetDemo(): String
 *
 * Usa el módulo 1 (Modulo1Admin) como backend de dominio/memoria.
 */
@WebService(
        targetNamespace = "http://miempresa.com/sorteos",
        serviceName = "SorteosService"
)
public class SorteosSoapApi {

    // ---- backend (del Módulo 1) ----
    private static final Modulo1Admin.Repo REPO = new Modulo1Admin.Repo();
    private static final Modulo1Admin.AdminService ADMIN = new Modulo1Admin.AdminService(REPO);

    // ganador por sorteo (opcional: para consultar luego si quieres)
    private static final Map<String, String> GANADORES = new HashMap<>();

    public SorteosSoapApi() {
        if (REPO.clientes.isEmpty() && REPO.sorteos.isEmpty()) {
            seedDemo();
        }
    }

    // ================== MÉTODOS SOAP ==================

    /** Lista los sorteos PENDIENTES del día (yyyy-MM-dd), ordenados por hora. */
    @WebMethod(operationName = "ListarSorteosProximos")
    public List<String> listarSorteosProximos(String yyyyMMdd) {
        try {
            LocalDate dia = LocalDate.parse(yyyyMMdd);
            return ADMIN.listarSorteosPorDia(dia);
        } catch (DateTimeParseException e) {
            return List.of("ERROR: fecha inválida (yyyy-MM-dd)");
        }
    }

    /** Crea un sorteo con fecha/hora específica (LocalDateTime SIN zona). */
    @WebMethod(operationName = "CrearSorteo")
    public String crearSorteo(String id, String clienteId, String fechaISO, double monto, String participantesCSV) {
        try {
            LocalDateTime fecha = LocalDateTime.parse(fechaISO); // p.ej. 2025-10-02T13:00
            List<String> parts = parseCsv(participantesCSV);
            return ADMIN.programarSorteoFijo(id, clienteId, fecha, monto, parts);
        } catch (Exception e) {
            return "ERROR: fecha inválida (usa 2025-10-02T13:00)";
        }
    }

    /**
     * Ejecuta un sorteo SIN validar la hora programada (mantiene Caso 2).
     * Selecciona al azar un ganador de la lista de participantes (por id),
     * lo marca EJECUTADO y devuelve "OK: Ganador=Nombre".
     */
    @WebMethod(operationName = "EjecutarSorteo")
    public String ejecutarSorteo(String sorteoId) {
        Modulo1Admin.Sorteo s = REPO.sorteos.get(sorteoId);
        if (s == null) return "ERROR: sorteo no existe";
        if (s.estatus == Modulo1Admin.Estatus.EJECUTADO) return "ERROR: ya ejecutado";
        if (s.participantesIds.isEmpty()) return "ERROR: sin participantes";

        // elegir 1 id al azar
        String participanteId = s.participantesIds.get(new Random().nextInt(s.participantesIds.size()));
        // buscar nombre del participante
        String key = s.clienteId + ":" + participanteId;
        Modulo1Admin.Participante p = REPO.participantes.get(key);
        String nombre = (p != null ? p.nombre : participanteId);

        s.estatus = Modulo1Admin.Estatus.EJECUTADO;
        GANADORES.put(s.id, nombre);

        return "OK: Ganador=" + nombre + " Ejecutado=" + LocalDateTime.now();
    }

    /** Restablece datos demo (clientes/participantes/sorteos). */
    @WebMethod(operationName = "ResetDemo")
    public String resetDemo() {
        REPO.clear();
        GANADORES.clear();
        seedDemo();
        return "OK: demo restablecida";
    }

    // ================== PUBLICACIÓN (main) ==================
    public static void main(String[] args) {
        String url = "http://localhost:8080/soap/sorteos";
        Endpoint.publish(url, new SorteosSoapApi());
        System.out.println("SOAP publicado en: " + url);
        System.out.println("WSDL: " + url + "?wsdl");
        System.out.println("Métodos: ListarSorteosProximos, CrearSorteo, EjecutarSorteo, ResetDemo");
        System.out.println("\nRecuerda: EjecutarSorteo NO valida hora (Caso 2), y las fechas se guardan como LocalDateTime SIN zona (origen del Caso 1).");
    }

    // ================== utilidades internas ==================
    private static List<String> parseCsv(String csv) {
        if (csv == null || csv.isBlank()) return List.of();
        return Arrays.stream(csv.split("\\s*,\\s*"))
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }

    private static void seedDemo() {
        // demo básica: 2 clientes, participantes y 3 sorteos a ~1–3 minutos
        ADMIN.crearCliente("CLI-001", "Cliente Uno");
        ADMIN.crearCliente("CLI-002", "Cliente Dos");

        ADMIN.agregarParticipante("CLI-001", "P-001", "Ana");
        ADMIN.agregarParticipante("CLI-001", "P-002", "Luis");
        ADMIN.agregarParticipante("CLI-001", "P-003", "María");

        LocalDateTime base = LocalDateTime.now().withSecond(0).withNano(0).plusMinutes(1);
        ADMIN.programarSorteoFijo("DR-1001", "CLI-001", base,              1000, List.of("P-001","P-002","P-003"));
        ADMIN.programarSorteoFijo("DR-1002", "CLI-001", base.plusMinutes(1), 500,  List.of("P-001","P-003"));
        ADMIN.programarSorteoFijo("DR-1003", "CLI-002", base.plusMinutes(2), 200,  List.of("P-002"));
    }
}
