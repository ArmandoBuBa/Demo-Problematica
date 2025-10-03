package com.demo.sorteos;

import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/**
 * MÓDULO 1 — Administración (modelo + memoria + calendarización)
 *
 * Qué incluye:
 * - Clientes y Participantes (participantes = clientes de nuestros clientes)
 * - Sorteos con:
 *   id, clienteId, fecha/hora programada (LocalDateTime SIN zona), monto, estatus (PENDIENTE/EJECUTADO),
 *   bandera "aleatorioDelMes" y la lista de participantes (por id).
 * - Calendarización:
 *   a) Fecha/hora específica
 *   b) Aleatorio dentro del mes (en una ventana horaria opcional)
 * - Consultas:
 *   - listar sorteos por día (yyyy-MM-dd)
 *   - listar participantes por cliente
 *
 * IMPORTANTE:
 * - La fecha y hora se guarda en LocalDateTime (SIN zona). Así representamos
 *   fielmente la situación actual y luego podremos evidenciar el "Caso 1"
 *   cuando agreguemos el contador del lado del cliente.
 */
public class Modulo1Admin {

    // ==================== ENTIDADES ====================

    public static class Cliente {
        public final String id;
        public final String nombre;
        public Cliente(String id, String nombre) {
            this.id = id; this.nombre = nombre;
        }
        @Override public String toString() { return id + " | " + nombre; }
    }

    public static class Participante {
        public final String id;         // único por cliente
        public final String clienteId;  // dueño
        public final String nombre;
        public Participante(String id, String clienteId, String nombre) {
            this.id = id; this.clienteId = clienteId; this.nombre = nombre;
        }
        @Override public String toString() { return id + " | " + nombre; }
    }

    public enum Estatus { PENDIENTE, EJECUTADO }

    public static class Sorteo {
        public final String id;
        public final String clienteId;
        public final LocalDateTime fechaHoraProgramada; // SIN zona (clave para el Caso 1)
        public final double monto;
        public Estatus estatus = Estatus.PENDIENTE;
        public final boolean aleatorioDelMes;
        public final List<String> participantesIds = new ArrayList<>(); // ids de Participante

        public Sorteo(String id, String clienteId, LocalDateTime fecha, double monto, boolean aleatorioDelMes) {
            this.id = id; this.clienteId = clienteId; this.fechaHoraProgramada = fecha;
            this.monto = monto; this.aleatorioDelMes = aleatorioDelMes;
        }

        @Override public String toString() {
            return id + " | " + fechaHoraProgramada + " | " + clienteId + " | $" + monto
                   + " | " + estatus + (aleatorioDelMes ? " | aleatorio" : "");
        }
    }

    // ==================== REPOSITORIOS EN MEMORIA ====================

    public static class Repo {
        public final Map<String, Cliente> clientes = new HashMap<>();
        // clave compuesta clienteId:participanteId
        public final Map<String, Participante> participantes = new HashMap<>();
        public final Map<String, Sorteo> sorteos = new HashMap<>();

        public void clear() { clientes.clear(); participantes.clear(); sorteos.clear(); }
    }

    // ==================== SERVICIO DE ADMINISTRACIÓN ====================

    public static class AdminService {
        private final Repo repo;
        public AdminService(Repo repo) { this.repo = repo; }

        // ----- Clientes -----
        public String crearCliente(String id, String nombre) {
            if (id == null || id.isBlank()) return "ERROR: id cliente requerido";
            if (repo.clientes.containsKey(id)) return "ERROR: cliente ya existe";
            repo.clientes.put(id, new Cliente(id, nombre == null ? "" : nombre));
            return "OK cliente: " + id;
        }

        // ----- Participantes -----
        public String agregarParticipante(String clienteId, String participanteId, String nombre) {
            if (!repo.clientes.containsKey(clienteId)) return "ERROR: cliente no existe";
            String key = keyPar(clienteId, participanteId);
            if (repo.participantes.containsKey(key)) return "ERROR: participante ya existe";
            repo.participantes.put(key, new Participante(participanteId, clienteId, nombre));
            return "OK participante: " + participanteId + " (cli=" + clienteId + ")";
        }

        public List<Participante> participantesDe(String clienteId) {
            return repo.participantes.values().stream()
                    .filter(p -> p.clienteId.equals(clienteId))
                    .sorted(Comparator.comparing(p -> p.id))
                    .collect(Collectors.toList());
        }

        // ----- Calendarización (fecha/hora fija) -----
        public String programarSorteoFijo(String sorteoId, String clienteId, LocalDateTime fechaHora, double monto, List<String> participantesIds) {
            if (sorteoId == null || sorteoId.isBlank()) return "ERROR: id sorteo requerido";
            if (!repo.clientes.containsKey(clienteId)) return "ERROR: cliente no existe";
            if (repo.sorteos.containsKey(sorteoId)) return "ERROR: sorteo ya existe";
            Sorteo s = new Sorteo(sorteoId, clienteId, fechaHora, monto, false);
            if (participantesIds != null) s.participantesIds.addAll(participantesIds);
            repo.sorteos.put(sorteoId, s);
            return "OK sorteo fijo: " + sorteoId + " @ " + fechaHora;
        }

        // ----- Calendarización (aleatorio dentro del mes) -----
        /**
         * Programa un sorteo en una fecha/hora aleatoria dentro de un YearMonth.
         * Puedes indicar una ventana horaria (por ejemplo 09:00-18:00).
         */
        public String programarSorteoAleatorioMes(
                String sorteoId,
                String clienteId,
                YearMonth mes,
                LocalTime desde,         // puede ser null -> usa 00:00
                LocalTime hasta,         // puede ser null -> usa 23:59
                double monto,
                List<String> participantesIds
        ) {
            if (sorteoId == null || sorteoId.isBlank()) return "ERROR: id sorteo requerido";
            if (!repo.clientes.containsKey(clienteId)) return "ERROR: cliente no existe";
            if (repo.sorteos.containsKey(sorteoId)) return "ERROR: sorteo ya existe";

            LocalDate diaRandom = diaAleatorio(mes);
            LocalTime horaRandom = horaAleatoria(
                    desde == null ? LocalTime.MIN : desde,
                    hasta == null ? LocalTime.of(23,59) : hasta
            );
            LocalDateTime fecha = LocalDateTime.of(diaRandom, horaRandom);

            Sorteo s = new Sorteo(sorteoId, clienteId, fecha, monto, true);
            if (participantesIds != null) s.participantesIds.addAll(participantesIds);
            repo.sorteos.put(sorteoId, s);
            return "OK sorteo aleatorio: " + sorteoId + " @ " + fecha;
        }

        // ----- Consultas -----
        /** Lista sorteos PENDIENTES de un día, ordenados por hora. */
        public List<String> listarSorteosPorDia(LocalDate dia) {
            return repo.sorteos.values().stream()
                    .filter(s -> s.estatus == Estatus.PENDIENTE)
                    .filter(s -> s.fechaHoraProgramada.toLocalDate().equals(dia))
                    .sorted(Comparator.comparing(s -> s.fechaHoraProgramada))
                    .map(Sorteo::toString)
                    .collect(Collectors.toList());
        }

        // ----- Utilidades internas -----
        private static String keyPar(String clienteId, String participanteId) {
            return clienteId + ":" + participanteId;
        }
        private static LocalDate diaAleatorio(YearMonth ym) {
            int day = 1 + new Random().nextInt(ym.lengthOfMonth());
            return ym.atDay(day);
        }
        private static LocalTime horaAleatoria(LocalTime desde, LocalTime hasta) {
            Random r = new Random();
            int start = desde.toSecondOfDay();
            int end   = hasta.toSecondOfDay();
            int s = start + r.nextInt(Math.max(1, end - start + 1));
            return LocalTime.ofSecondOfDay(s);
        }
    }

    // ==================== DEMO por consola (opcional) ====================
    public static void main(String[] args) {
        Repo repo = new Repo();
        AdminService admin = new AdminService(repo);

        // 1) Clientes
        System.out.println(admin.crearCliente("CLI-001", "Cliente Uno"));
        System.out.println(admin.crearCliente("CLI-002", "Cliente Dos"));

        // 2) Participantes (del cliente 1)
        System.out.println(admin.agregarParticipante("CLI-001", "P-001", "Ana"));
        System.out.println(admin.agregarParticipante("CLI-001", "P-002", "Luis"));
        System.out.println(admin.agregarParticipante("CLI-001", "P-003", "María"));

        // 3) Programar un sorteo FIJO en ~2 minutos
        LocalDateTime en2 = LocalDateTime.now().withSecond(0).withNano(0).plusMinutes(2);
        System.out.println(admin.programarSorteoFijo(
                "S-1001", "CLI-001", en2, 1200.0, List.of("P-001","P-003")
        ));

        // 4) Programar un sorteo ALEATORIO en el mes actual (ventana 09:00-18:00)
        YearMonth hoy = YearMonth.now();
        System.out.println(admin.programarSorteoAleatorioMes(
                "S-1002", "CLI-001", hoy, LocalTime.of(9,0), LocalTime.of(18,0), 800.0, List.of("P-001","P-002","P-003")
        ));

        // 5) Listar sorteos del día de hoy
        System.out.println("\nSorteos de hoy:");
        admin.listarSorteosPorDia(LocalDate.now()).forEach(s -> System.out.println("  " + s));

        // 6) Ver participantes del cliente
        System.out.println("\nParticipantes de CLI-001:");
        admin.participantesDe("CLI-001").forEach(p -> System.out.println("  " + p));

        System.out.println("\n(Fecha/Hora se guarda como LocalDateTime SIN zona; esto nos permite reproducir luego el Caso 1 en el contador).");
    }
}
