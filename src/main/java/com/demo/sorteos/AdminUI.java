package com.demo.sorteos;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.LocalTime;
import java.util.List;
import java.util.Random;

/**
 * Admin UI (cliente sencillo contra el API SOAP):
 * - Listar sorteos del día.
 * - Crear sorteo fijo (fecha/hora ISO).
 * - Crear sorteo aleatorio dentro del mes (elige fecha/hora y llama a CrearSorteo).
 * - Reset demo.
 *
 * Requiere que SorteosSoapApi esté levantado.
 */
public class AdminUI extends JFrame {

    // Campos para crear sorteo
    private final JTextField fId = new JTextField(10);
    private final JTextField fCli = new JTextField(8);
    private final JTextField fFechaISO = new JTextField(16);
    private final JTextField fMonto = new JTextField(6);
    private final JTextField fParts = new JTextField(18);

    // Día a listar
    private final JTextField fDia = new JTextField(10);

    private final JButton btnCrearFijo = new JButton("Crear sorteo FIJO");
    private final JButton btnCrearRnd  = new JButton("Crear ALEATORIO (mes)");
    private final JButton btnListar    = new JButton("Listar (día)");
    private final JButton btnReset     = new JButton("Reset demo");

    private final DefaultTableModel model = new DefaultTableModel(
            new Object[]{"ID","Programado","Cliente","Monto"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JTable tabla = new JTable(model);
    private final JTextArea log = new JTextArea();

    public AdminUI() {
        super("Administración de Sorteos (Cliente SOAP)");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(900, 600);
        setLocationByPlatform(true);

        // ===== Panel de creación =====
        JPanel create = new JPanel(new GridBagLayout());
        GridBagConstraints gc = new GridBagConstraints();
        gc.insets = new Insets(4,6,4,6);
        gc.fill = GridBagConstraints.HORIZONTAL;

        int r = 0;
        gc.gridx = 0; gc.gridy = r; create.add(new JLabel("ID:"), gc);
        gc.gridx = 1; gc.gridy = r; create.add(fId, gc);
        gc.gridx = 2; gc.gridy = r; create.add(new JLabel("ClienteId:"), gc);
        gc.gridx = 3; gc.gridy = r; create.add(fCli, gc);
        r++;
        gc.gridx = 0; gc.gridy = r; create.add(new JLabel("Fecha ISO (yyyy-MM-ddTHH:mm):"), gc);
        gc.gridx = 1; gc.gridy = r; gc.gridwidth = 3; create.add(fFechaISO, gc); gc.gridwidth = 1;
        r++;
        gc.gridx = 0; gc.gridy = r; create.add(new JLabel("Monto:"), gc);
        gc.gridx = 1; gc.gridy = r; create.add(fMonto, gc);
        gc.gridx = 2; gc.gridy = r; create.add(new JLabel("Participantes CSV (ids):"), gc);
        gc.gridx = 3; gc.gridy = r; create.add(fParts, gc);
        r++;
        gc.gridx = 0; gc.gridy = r; create.add(btnCrearFijo, gc);
        gc.gridx = 1; gc.gridy = r; create.add(btnCrearRnd, gc);

        // Valores por defecto útiles
        fCli.setText("CLI-001");
        fMonto.setText("1000");
        fParts.setText("P-001,P-002,P-003");
        fFechaISO.setText(LocalDateTime.now().withSecond(0).withNano(0).plusMinutes(3).toString());

        // ===== Panel de listado =====
        JPanel list = new JPanel(new FlowLayout(FlowLayout.LEFT));
        fDia.setText(LocalDate.now().toString());
        list.add(new JLabel("Día (yyyy-MM-dd):"));
        list.add(fDia);
        list.add(btnListar);
        list.add(Box.createHorizontalStrut(16));
        list.add(btnReset);

        // Tabla + Log
        tabla.setRowHeight(22);
        JScrollPane spTabla = new JScrollPane(tabla);
        log.setEditable(false);
        log.setFont(new Font("Consolas", Font.PLAIN, 12));
        JScrollPane spLog = new JScrollPane(log);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, spTabla, spLog);
        split.setResizeWeight(0.6);

        add(create, BorderLayout.NORTH);
        add(list, BorderLayout.CENTER);
        add(split, BorderLayout.SOUTH);

        // Acciones
        btnCrearFijo.addActionListener(e -> crearFijo());
        btnCrearRnd.addActionListener(e -> crearAleatorioMes());
        btnListar.addActionListener(e -> listar());
        btnReset.addActionListener(e -> resetDemo());

        // Carga inicial
        listar();
    }

    private void crearFijo() {
        try {
            String id = fId.getText().trim();
            String cli = fCli.getText().trim();
            String fechaISO = fFechaISO.getText().trim();
            double monto = Double.parseDouble(fMonto.getText().trim());
            String parts = fParts.getText().trim();

            String r = SoapAdmin.crearSorteo(id, cli, fechaISO, monto, parts);
            log("Crear FIJO: " + r);
            if (r.startsWith("OK")) listar();
        } catch (Exception ex) {
            log("ERROR crear FIJO: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void crearAleatorioMes() {
        try {
            String id = fId.getText().trim();
            String cli = fCli.getText().trim();
            double monto = Double.parseDouble(fMonto.getText().trim());
            String parts = fParts.getText().trim();

            // Elegir una fecha/hora aleatoria dentro del mes actual (09:00-18:00)
            YearMonth ym = YearMonth.now();
            int maxDay = ym.lengthOfMonth();
            int dia = 1 + new Random().nextInt(maxDay);
            LocalDate d = ym.atDay(dia);
            LocalTime t = LocalTime.of(9,0).plusMinutes(new Random().nextInt((18-9)*60));
            LocalDateTime fecha = LocalDateTime.of(d, t);

            String r = SoapAdmin.crearSorteo(id, cli, fecha.toString(), monto, parts);
            log("Crear ALEATORIO: " + r + " @ " + fecha);
            if (r.startsWith("OK")) listar();
        } catch (Exception ex) {
            log("ERROR crear ALEATORIO: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void listar() {
        try {
            model.setRowCount(0);
            String dia = fDia.getText().trim();
            List<String> lista = SoapClient.listar(dia);
            for (String row : lista) {
                String[] p = row.split("\\|");
                if (p.length >= 4) {
                    model.addRow(new Object[]{ p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim().replace("$","") });
                }
            }
            log("Listado " + dia + ": " + model.getRowCount() + " sorteo(s)");
        } catch (Exception ex) {
            log("ERROR listar: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void resetDemo() {
        try {
            String r = SoapAdmin.resetDemo();
            log("Reset: " + r);
            listar();
        } catch (Exception ex) {
            log("ERROR reset: " + ex.getMessage());
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void log(String m) {
        log.append("[" + LocalDateTime.now().withNano(0) + "] " + m + "\n");
        log.setCaretPosition(log.getDocument().getLength());
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new AdminUI().setVisible(true));
    }
}
