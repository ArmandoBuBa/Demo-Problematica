package com.demo.sorteos;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Contador (vista cliente) con UI simple:
 * - Muestra la lista de sorteos pendientes (hoy).
 * - Selecciona el más próximo y hace cuenta regresiva usando HORA LOCAL (Caso 1).
 * - Permite ejecutar "ahora" (antes de tiempo) para demostrar que la API lo permite (Caso 2).
 *
 * Requiere que el SOAP esté levantado (SorteosSoapApi).
 */
public class ContadorUI extends JFrame {

    private final JTextField fDia = new JTextField(10);
    private final JButton btnRefrescar = new JButton("Refrescar");
    private final JButton btnIniciar = new JButton("Iniciar");
    private final JButton btnPausar = new JButton("Pausar");
    private final JButton btnEjecutarAhora = new JButton("Ejecutar ahora (simular cliente)");

    private final JLabel lblZona = new JLabel();
    private final JLabel lblSeleccion = new JLabel("—");
    private final JLabel lblCuenta = new JLabel("—");

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID", "Programado", "Cliente", "Monto"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable tabla = new JTable(model);

    private final JTextArea log = new JTextArea();

    private volatile boolean running = false;     // ciclo de contador
    private LocalDateTime objetivo = null;        // fecha/hora del sorteo seleccionado
    private String sorteoActualId = null;         // id del sorteo seleccionado

    private final Timer uiTimer; // para actualizar la cuenta regresiva en pantalla

    public ContadorUI() {
        super("Contador de Sorteos (Cliente)");

        // ====== UI ======
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(840, 560);
        setLocationByPlatform(true);

        // Top: filtros y acciones
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT));
        fDia.setText(LocalDate.now().toString());
        top.add(new JLabel("Día (yyyy-MM-dd):"));
        top.add(fDia);
        top.add(btnRefrescar);
        top.add(Box.createHorizontalStrut(12));
        top.add(btnIniciar);
        top.add(btnPausar);
        top.add(Box.createHorizontalStrut(12));
        top.add(btnEjecutarAhora);

        // Centro: tabla con sorteos
        tabla.setRowHeight(22);
        JScrollPane spTabla = new JScrollPane(tabla);

        // Info: zona/selección/cuenta regresiva
        JPanel mid = new JPanel(new GridLayout(3,1));
        lblZona.setText("Zona HORARIA local: " + ZoneId.systemDefault() + " (el servidor guarda sin zona)");
        lblZona.setForeground(new Color(0x444444));
        lblSeleccion.setFont(lblSeleccion.getFont().deriveFont(Font.BOLD, 14f));
        lblCuenta.setFont(lblCuenta.getFont().deriveFont(Font.BOLD, 24f));
        lblCuenta.setForeground(new Color(0x1565C0));
        mid.add(lblZona);
        mid.add(lblSeleccion);
        mid.add(lblCuenta);

        // Log
        log.setEditable(false);
        log.setFont(new Font("Consolas", Font.PLAIN, 12));
        JScrollPane spLog = new JScrollPane(log);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, spTabla, spLog);
        split.setResizeWeight(0.55);

        add(top, BorderLayout.NORTH);
        add(mid, BorderLayout.CENTER);
        add(split, BorderLayout.SOUTH);

        // ====== Eventos ======
        btnRefrescar.addActionListener(e -> cargarLista());
        btnIniciar.addActionListener(e -> iniciar());
        btnPausar.addActionListener(e -> pausar());
        btnEjecutarAhora.addActionListener(e -> ejecutarAhora());

        // Timer de UI para actualizar cuenta regresiva cada segundo
        uiTimer = new Timer(1000, e -> actualizarCuentaEnPantalla());
        uiTimer.start();

        // Carga inicial
        cargarLista();
    }

    // ====== Lógica ======

    private void cargarLista() {
        try {
            model.setRowCount(0);
            List<String> lista = SoapClient.listar(fDia.getText().trim());
            for (String row : lista) {
                // Formato esperado (lo devolvemos desde el API):
                //   "ID | 2025-10-02T15:30 | CLI-001 | 1200.0 | PENDIENTE ..."
                String[] p = row.split("\\|");
                if (p.length >= 4) {
                    String id = p[0].trim();
                    String fecha = p[1].trim();
                    String cliente = p[2].trim();
                    String monto = p[3].trim().replace("$", "");
                    model.addRow(new Object[]{id, fecha, cliente, monto});
                }
            }
            log("Lista cargada: " + model.getRowCount() + " sorteo(s)");

            // Selecciona el más próximo (primera fila) si hay
            if (model.getRowCount() > 0) {
                tabla.setRowSelectionInterval(0, 0);
                seleccionarFila(0);
            } else {
                objetivo = null;
                sorteoActualId = null;
                lblSeleccion.setText("No hay sorteos pendientes.");
                lblCuenta.setText("—");
            }

        } catch (Exception ex) {
            log("ERROR al cargar lista: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void seleccionarFila(int row) {
        if (row < 0 || row >= model.getRowCount()) return;
        String id = (String) model.getValueAt(row, 0);
        String fechaTxt = (String) model.getValueAt(row, 1);
        LocalDateTime fh = LocalDateTime.parse(fechaTxt);
        sorteoActualId = id;
        objetivo = fh;
        lblSeleccion.setText("Seleccionado: " + id + " @ " + fechaTxt + " (usando hora LOCAL)");
        actualizarCuentaEnPantalla();
    }

    private void iniciar() {
        if (sorteoActualId == null || objetivo == null) {
            log("No hay sorteo seleccionado.");
            return;
        }
        running = true;
        log("Contador iniciado para " + sorteoActualId + " (" + objetivo + ")");
        new Thread(this::cicloContador, "contador-loop").start();
    }

    private void pausar() {
        running = false;
        log("Contador pausado.");
    }

    private void ejecutarAhora() {
        if (sorteoActualId == null) {
            log("No hay sorteo seleccionado.");
            return;
        }
        int conf = JOptionPane.showConfirmDialog(this,
                "¿Ejecutar AHORA el sorteo " + sorteoActualId + "?\n(Esto demuestra el Caso 2: la API lo permite antes de la hora)",
                "Confirmar ejecución anticipada",
                JOptionPane.YES_NO_OPTION);
        if (conf != JOptionPane.YES_OPTION) return;

        try {
            String r = SoapClient.ejecutar(sorteoActualId);
            log("EJECUTADO (manual): " + r);
            // refrescar lista para que desaparezca el ya ejecutado
            cargarLista();
        } catch (Exception ex) {
            log("ERROR ejecutando: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void cicloContador() {
        while (running) {
            try {
                if (sorteoActualId == null || objetivo == null) {
                    Thread.sleep(1000);
                    continue;
                }
                if (!LocalDateTime.now().isBefore(objetivo)) {
                    // Llegó la hora (según esta PC) -> ejecuta
                    String r = SoapClient.ejecutar(sorteoActualId);
                    log("EJECUTADO (por hora local): " + r);
                    running = false;

                    // Actualiza lista y toma el siguiente
                    SwingUtilities.invokeLater(this::cargarLista);
                    break;
                }
                Thread.sleep(500);
            } catch (Exception ex) {
                log("ERROR en contador: " + ex.getMessage());
                try { Thread.sleep(2000); } catch (InterruptedException ignored) {}
            }
        }
    }

    private void actualizarCuentaEnPantalla() {
        if (objetivo == null) {
            lblCuenta.setText("—");
            return;
        }
        Duration d = Duration.between(LocalDateTime.now(), objetivo);
        if (d.isNegative()) d = Duration.ZERO;
        lblCuenta.setText("Cuenta regresiva: " + fmt(d));
    }

    // ===== util =====

    private static String fmt(Duration d) {
        long s = d.getSeconds();
        long h = s / 3600; s %= 3600;
        long m = s / 60;   s %= 60;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    private void log(String m) {
        SwingUtilities.invokeLater(() -> {
            log.append("[" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) + "] " + m + "\n");
            log.setCaretPosition(log.getDocument().getLength());
        });
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ContadorUI().setVisible(true));
    }
}
