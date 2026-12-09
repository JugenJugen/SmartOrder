/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.smartorder.view;

/**
 *
 * @author angel
 */
import com.mycompany.smartorder.controller.PedidoClienteController;
import java.awt.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.table.DefaultTableModel;
import com.mycompany.smartorder.excepciones.ConexionException;
import java.util.ArrayList;
import java.util.Map;

public class FormPedido extends JFrame {

    private static final Color BG_MAIN = new Color(24, 28, 36);
    private static final Color BG_CARD = new Color(34, 39, 50);
    private static final Color BG_INPUT = new Color(45, 51, 64);
    private static final Color ACCENT_ORANGE = new Color(245, 145, 65);
    private static final Color TEXT_PRIMARY = new Color(240, 243, 248);
    private static final Color TEXT_MUTED = new Color(165, 174, 190);
    private static final Color BORDER_COLOR = new Color(62, 70, 88);

    private PedidoClienteController controlador;
    private final List pedidosCache = new ArrayList();

    private JTextField txtBuscarId;
    private JComboBox<String> cmbFiltroMesa;
    private JComboBox<String> cmbFiltroEstado;
    private JTable tblPedidos;
    private DefaultTableModel modeloTabla;

    private JLabel lblPedidoSeleccionado;
    private JLabel lblEstadoBadge;
    private JLabel lblModalidadMesa;
    private JLabel lblTotalPedido;
    private JProgressBar barraProgreso;
    private JTextArea txtDetalleOrden;
    private JComboBox<String> cmbMedioPago;
    private JLabel lblEstadoPago;

    public FormPedido() {
        setTitle("SmartOrder - Seguimiento de Pedidos en Tiempo Real");
        setSize(1080, 680);
        setMinimumSize(new Dimension(960, 600));
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        initComponents();
        cargarFiltrosMesa();
        cargarPedidos();

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                cerrarConexion();
            }
        });
    }

    private synchronized PedidoClienteController obtenerControlador() throws ConexionException {
        if (controlador == null) {
            controlador = new PedidoClienteController("localhost", 5555, "SEGUIMIENTO", 1);
            controlador.setOnEvento(ev -> SwingUtilities.invokeLater(this::cargarPedidos));
        }
        return controlador;
    }

    private synchronized void cerrarConexion() {
        if (controlador != null) {
            controlador.cerrar();
            controlador = null;
        }
    }

    private void initComponents() {
        JPanel root = new JPanel(new BorderLayout(16, 16));
        root.setBackground(BG_MAIN);
        root.setBorder(new EmptyBorder(18, 20, 18, 20));
        setContentPane(root);

        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setBackground(BG_CARD);
        header.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COLOR, 1, true),
                new EmptyBorder(14, 18, 14, 18)
        ));

        JPanel titleBox = new JPanel(new GridLayout(2, 1, 0, 4));
        titleBox.setOpaque(false);
        JLabel lblTitulo = new JLabel("Seguimiento de Pedidos en Tiempo Real");
        lblTitulo.setFont(new Font("Segoe UI", Font.BOLD, 20));
        lblTitulo.setForeground(TEXT_PRIMARY);

        JLabel lblSub = new JLabel("Consulta el estado de preparación, tiempo estimado y estado de pago de cada orden");
        lblSub.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblSub.setForeground(TEXT_MUTED);
        titleBox.add(lblTitulo);
        titleBox.add(lblSub);

        JButton btnActualizar = crearBoton("Actualizar Estado", ACCENT_ORANGE, BG_MAIN);
        btnActualizar.addActionListener(e -> {
            cargarPedidos();
            FormAuditoriaLogs.registrarEvento("INFO", "Seguimiento", "Consulta manual de estado de pedidos.");
        });

        header.add(titleBox, BorderLayout.CENTER);
        header.add(btnActualizar, BorderLayout.EAST);
        root.add(header, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel(new GridLayout(1, 2, 16, 0));
        centerPanel.setOpaque(false);

        JPanel leftCard = new JPanel(new BorderLayout(10, 12));
        leftCard.setBackground(BG_CARD);
        leftCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COLOR, 1, true),
                new EmptyBorder(14, 14, 14, 14)
        ));

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filterPanel.setOpaque(false);

        txtBuscarId = new JTextField(7);
        estilizarCampoTexto(txtBuscarId);

        cmbFiltroMesa = new JComboBox<>();
        estilizarCombo(cmbFiltroMesa);

        cmbFiltroEstado = new JComboBox<>(new String[]{
            "Todos", "Recibido", "En preparación", "Listo", "Entregado", "Cancelado"
        });
        estilizarCombo(cmbFiltroEstado);

        JButton btnFiltrar = crearBoton("Filtrar", BG_INPUT, TEXT_PRIMARY);
        btnFiltrar.addActionListener(e -> aplicarFiltrosATabla());

        filterPanel.add(crearEtiqueta("ID:"));
        filterPanel.add(txtBuscarId);
        filterPanel.add(crearEtiqueta("Mesa:"));
        filterPanel.add(cmbFiltroMesa);
        filterPanel.add(crearEtiqueta("Estado:"));
        filterPanel.add(cmbFiltroEstado);
        filterPanel.add(btnFiltrar);

        String[] columnas = {"ID Pedido", "Ubicación", "Modalidad", "Estado", "Total"};
        modeloTabla = new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tblPedidos = new JTable(modeloTabla);
        tblPedidos.setBackground(BG_INPUT);
        tblPedidos.setForeground(TEXT_PRIMARY);
        tblPedidos.setSelectionBackground(ACCENT_ORANGE);
        tblPedidos.setSelectionForeground(BG_MAIN);
        tblPedidos.setRowHeight(28);
        tblPedidos.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        tblPedidos.getTableHeader().setBackground(BG_MAIN);
        tblPedidos.getTableHeader().setForeground(ACCENT_ORANGE);
        tblPedidos.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 13));
        tblPedidos.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tblPedidos.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                mostrarDetalleSeleccionado();
            }
        });

        JScrollPane scrollTabla = new JScrollPane(tblPedidos);
        scrollTabla.getViewport().setBackground(BG_INPUT);
        scrollTabla.setBorder(new LineBorder(BORDER_COLOR, 1));

        leftCard.add(filterPanel, BorderLayout.NORTH);
        leftCard.add(scrollTabla, BorderLayout.CENTER);

        JPanel rightCard = new JPanel(new BorderLayout(10, 12));
        rightCard.setBackground(BG_CARD);
        rightCard.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COLOR, 1, true),
                new EmptyBorder(16, 16, 16, 16)
        ));

        JPanel infoTop = new JPanel(new GridLayout(4, 1, 0, 6));
        infoTop.setOpaque(false);

        lblPedidoSeleccionado = new JLabel("Selecciona un pedido de la lista");
        lblPedidoSeleccionado.setFont(new Font("Segoe UI", Font.BOLD, 17));
        lblPedidoSeleccionado.setForeground(TEXT_PRIMARY);

        lblEstadoBadge = new JLabel("Estado actual: --");
        lblEstadoBadge.setFont(new Font("Segoe UI", Font.BOLD, 14));
        lblEstadoBadge.setForeground(ACCENT_ORANGE);

        lblModalidadMesa = new JLabel("Mesa / Modalidad: --");
        lblModalidadMesa.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        lblModalidadMesa.setForeground(TEXT_MUTED);

        barraProgreso = new JProgressBar(0, 100);
        barraProgreso.setValue(0);
        barraProgreso.setStringPainted(true);
        barraProgreso.setString("Sin selección");
        barraProgreso.setForeground(ACCENT_ORANGE);
        barraProgreso.setBackground(BG_INPUT);
        barraProgreso.setPreferredSize(new Dimension(100, 24));

        infoTop.add(lblPedidoSeleccionado);
        infoTop.add(lblEstadoBadge);
        infoTop.add(lblModalidadMesa);
        infoTop.add(barraProgreso);

        txtDetalleOrden = new JTextArea();
        txtDetalleOrden.setEditable(false);
        txtDetalleOrden.setBackground(BG_INPUT);
        txtDetalleOrden.setForeground(TEXT_PRIMARY);
        txtDetalleOrden.setFont(new Font("Consolas", Font.PLAIN, 13));
        txtDetalleOrden.setBorder(new EmptyBorder(10, 10, 10, 10));
        txtDetalleOrden.setText("Aquí se mostrarán los productos, cantidades y observaciones del pedido.");

        JScrollPane scrollDetalle = new JScrollPane(txtDetalleOrden);
        scrollDetalle.setBorder(new LineBorder(BORDER_COLOR, 1));

        JPanel pagoPanel = new JPanel(new GridLayout(3, 1, 6, 6));
        pagoPanel.setBackground(BG_INPUT);
        pagoPanel.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COLOR, 1, true),
                new EmptyBorder(10, 12, 10, 12)
        ));

        lblTotalPedido = new JLabel("Total a pagar: ₡0.00");
        lblTotalPedido.setFont(new Font("Segoe UI", Font.BOLD, 15));
        lblTotalPedido.setForeground(TEXT_PRIMARY);

        JPanel pagoRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        pagoRow.setOpaque(false);
        cmbMedioPago = new JComboBox<>(new String[]{"Tarjeta", "SINPE Móvil", "Efectivo"});
        estilizarCombo(cmbMedioPago);

        JButton btnRegistrarPago = crearBoton("Simular Pago", ACCENT_ORANGE, BG_MAIN);
        btnRegistrarPago.addActionListener(e -> registrarPagoSimulado());

        pagoRow.add(crearEtiqueta("Medio:"));
        pagoRow.add(cmbMedioPago);
        pagoRow.add(btnRegistrarPago);

        lblEstadoPago = new JLabel("Estado de pago: Pendiente");
        lblEstadoPago.setFont(new Font("Segoe UI", Font.ITALIC, 12));
        lblEstadoPago.setForeground(TEXT_MUTED);

        pagoPanel.add(lblTotalPedido);
        pagoPanel.add(pagoRow);
        pagoPanel.add(lblEstadoPago);

        rightCard.add(infoTop, BorderLayout.NORTH);
        rightCard.add(scrollDetalle, BorderLayout.CENTER);
        rightCard.add(pagoPanel, BorderLayout.SOUTH);

        centerPanel.add(leftCard);
        centerPanel.add(rightCard);
        root.add(centerPanel, BorderLayout.CENTER);
    }

    private void cargarFiltrosMesa() {
        cmbFiltroMesa.removeAllItems();
        cmbFiltroMesa.addItem("Todas");
        cmbFiltroMesa.addItem("Para llevar / Barra");

        new SwingWorker<List, Void>() {
            @Override
            protected List doInBackground() throws Exception {
                return obtenerControlador().obtenerMesas();
            }

            @Override
            protected void done() {
                try {
                    Object raw = get();
                    if (raw instanceof List) {
                        for (Object obj : (List) raw) {
                            if (obj instanceof Map) {
                                Map m = (Map) obj;
                                Object numObj = m.get("numero");
                                if (numObj instanceof Number) {
                                    cmbFiltroMesa.addItem("Mesa #" + ((Number) numObj).intValue());
                                }
                            } else if (obj != null) {
                                try {
                                    java.lang.reflect.Method met = obj.getClass().getMethod("getNumeroMesa");
                                    Object val = met.invoke(obj);
                                    if (val instanceof Number) {
                                        cmbFiltroMesa.addItem("Mesa #" + ((Number) val).intValue());
                                    }
                                } catch (Exception ignored) {
                                }
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
            }
        }.execute();
    }

    private Map buscarPedidoPorId(int id) {
        for (Object obj : pedidosCache) {
            if (obj instanceof Map) {
                Map p = (Map) obj;
                int pid = (p.get("id") instanceof Number) ? ((Number) p.get("id")).intValue() : 0;
                if (pid == id) {
                    return p;
                }
            }
        }
        return null;
    }

    private void cargarPedidos() {
        new SwingWorker<List, Void>() {
            @Override
            protected List doInBackground() throws Exception {
                return obtenerControlador().listarPedidos();
            }

            @Override
            protected void done() {
                pedidosCache.clear();
                try {
                    Object raw = get();
                    if (raw instanceof List) {
                        for (Object item : (List) raw) {
                            if (item instanceof Map) {
                                pedidosCache.add(item);
                            }
                        }
                    }
                } catch (Exception ex) {
                    Throwable causa = (ex.getCause() != null) ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(
                            FormPedido.this,
                            "No se pudieron consultar los pedidos desde el servidor:\n" + causa.getMessage(),
                            "Error de comunicación",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
                aplicarFiltrosATabla();
            }
        }.execute();
    }

    private void aplicarFiltrosATabla() {
        modeloTabla.setRowCount(0);

        String textoId = (txtBuscarId != null) ? txtBuscarId.getText().trim() : "";
        String filtroMesa = (cmbFiltroMesa != null && cmbFiltroMesa.getSelectedItem() != null)
                ? cmbFiltroMesa.getSelectedItem().toString() : "Todas";
        String filtroEstado = (cmbFiltroEstado != null && cmbFiltroEstado.getSelectedItem() != null)
                ? cmbFiltroEstado.getSelectedItem().toString() : "Todos";

        for (Object obj : pedidosCache) {
            if (!(obj instanceof Map)) {
                continue;
            }
            Map p = (Map) obj;
            int id = (p.get("id") instanceof Number) ? ((Number) p.get("id")).intValue() : 0;

            if (!textoId.isEmpty() && !String.valueOf(id).equals(textoId)) {
                continue;
            }

            int numMesa = (p.get("mesa") instanceof Number) ? ((Number) p.get("mesa")).intValue() : 0;
            String ubicacion = (numMesa > 0) ? "Mesa #" + numMesa : "Para llevar / Barra";

            if (!"Todas".equals(filtroMesa) && !ubicacion.equalsIgnoreCase(filtroMesa)) {
                continue;
            }

            String estado = (p.get("estado") != null && !String.valueOf(p.get("estado")).isBlank())
                    ? String.valueOf(p.get("estado")).trim() : "Recibido";

            if (!"Todos".equals(filtroEstado) && !estado.equalsIgnoreCase(filtroEstado)) {
                continue;
            }

            String modalidad = (p.get("tipoPedido") != null && !String.valueOf(p.get("tipoPedido")).isBlank())
                    ? String.valueOf(p.get("tipoPedido")).trim()
                    : (numMesa > 0 ? "Local" : "Para llevar");

            double total = (p.get("total") instanceof Number)
                    ? ((Number) p.get("total")).doubleValue()
                    : calcularTotalDesdeMapa(p);

            modeloTabla.addRow(new Object[]{
                id,
                ubicacion,
                modalidad,
                estado,
                String.format("₡%.2f", total)
            });
        }
    }

    private void mostrarDetalleSeleccionado() {
        int fila = tblPedidos.getSelectedRow();
        if (fila < 0) {
            return;
        }

        int idPedido = Integer.parseInt(modeloTabla.getValueAt(fila, 0).toString());
        Map seleccionado = buscarPedidoPorId(idPedido);
        if (seleccionado == null) {
            return;
        }

        String estado = (seleccionado.get("estado") != null)
                ? String.valueOf(seleccionado.get("estado")).trim() : "Recibido";
        int numMesa = (seleccionado.get("mesa") instanceof Number)
                ? ((Number) seleccionado.get("mesa")).intValue() : 0;
        String ubicacion = (numMesa > 0)
                ? "Mesa #" + numMesa + " (Consumo en local)"
                : "Barra / Para llevar";

        lblPedidoSeleccionado.setText("Orden #" + idPedido);
        lblEstadoBadge.setText("Estado actual: " + estado.toUpperCase());
        lblModalidadMesa.setText("Ubicación: " + ubicacion);
        actualizarBarraProgreso(estado);

        StringBuilder sb = new StringBuilder();
        sb.append("DETALLE DE PRODUCTOS\n");
        sb.append("--------------------------------------------------\n");

        Object itemsObj = seleccionado.get("items");
        if (!(itemsObj instanceof List)) {
            itemsObj = seleccionado.get("detalles");
        }

        if (itemsObj instanceof List && !((List) itemsObj).isEmpty()) {
            for (Object item : (List) itemsObj) {
                if (item instanceof Map) {
                    Map d = (Map) item;
                    Object prodObj = d.get("producto") != null ? d.get("producto") : d.get("nombre");
                    String nombreProd = prodObj != null ? String.valueOf(prodObj) : "Producto";
                    int cantidad = (d.get("cantidad") instanceof Number) ? ((Number) d.get("cantidad")).intValue() : 1;
                    double precio = (d.get("precio") instanceof Number) ? ((Number) d.get("precio")).doubleValue() : 0.0;
                    double subtotal = (d.get("subtotal") instanceof Number)
                            ? ((Number) d.get("subtotal")).doubleValue()
                            : (precio * cantidad);
                    sb.append(String.format("• %dx %s  (₡%.2f)\n", cantidad, nombreProd, subtotal));
                }
            }
        } else {
            sb.append("Sin líneas de detalle registradas.\n");
        }

        Object obs = seleccionado.get("observacion");
        if (obs != null && !String.valueOf(obs).isBlank()) {
            sb.append("\nObservación: ").append(String.valueOf(obs).trim()).append("\n");
        }
        sb.append("--------------------------------------------------\n");
        txtDetalleOrden.setText(sb.toString());

        double total = (seleccionado.get("total") instanceof Number)
                ? ((Number) seleccionado.get("total")).doubleValue()
                : calcularTotalDesdeMapa(seleccionado);
        lblTotalPedido.setText(String.format("Total a pagar: ₡%.2f", total));
        lblEstadoPago.setText("Estado de pago: Pendiente de confirmación");
    }

    private void actualizarBarraProgreso(String estado) {
        if ("Recibido".equalsIgnoreCase(estado)) {
            barraProgreso.setValue(25);
            barraProgreso.setForeground(ACCENT_ORANGE);
            barraProgreso.setString("25% - Recibido en cocina");
        } else if ("En preparación".equalsIgnoreCase(estado) || "En preparacion".equalsIgnoreCase(estado)) {
            barraProgreso.setValue(60);
            barraProgreso.setForeground(ACCENT_ORANGE);
            barraProgreso.setString("60% - En preparación");
        } else if ("Listo".equalsIgnoreCase(estado)) {
            barraProgreso.setValue(90);
            barraProgreso.setForeground(new Color(88, 196, 130));
            barraProgreso.setString("90% - Listo para entregar");
        } else if ("Entregado".equalsIgnoreCase(estado)) {
            barraProgreso.setValue(100);
            barraProgreso.setForeground(new Color(88, 196, 130));
            barraProgreso.setString("100% - Entregado");
        } else {
            barraProgreso.setValue(100);
            barraProgreso.setForeground(new Color(220, 85, 85));
            barraProgreso.setString("Pedido Cancelado");
        }
    }

    private void registrarPagoSimulado() {
        int fila = tblPedidos.getSelectedRow();
        if (fila < 0) {
            JOptionPane.showMessageDialog(this, "Selecciona primero un pedido de la tabla.",
                    "Aviso", JOptionPane.WARNING_MESSAGE);
            return;
        }
        String idPedido = modeloTabla.getValueAt(fila, 0).toString();
        String medio = (String) cmbMedioPago.getSelectedItem();
        lblEstadoPago.setText("Estado de pago: PAGADO vía " + medio + " (Simulado)");
        lblEstadoPago.setForeground(new Color(88, 196, 130));

        FormAuditoriaLogs.registrarEvento("PAGO", "Caja/Cliente",
                "Pago simulado registrado para Pedido #" + idPedido + " mediante " + medio);
        JOptionPane.showMessageDialog(this,
                "Pago simulado registrado con éxito para el Pedido #" + idPedido + " (" + medio + ").",
                "Pago Confirmado", JOptionPane.INFORMATION_MESSAGE);
    }

    private double calcularTotalDesdeMapa(Map p) {
        double suma = 0.0;
        Object itemsObj = p.get("items");
        if (!(itemsObj instanceof List)) {
            itemsObj = p.get("detalles");
        }
        if (itemsObj instanceof List) {
            for (Object item : (List) itemsObj) {
                if (item instanceof Map) {
                    Map d = (Map) item;
                    if (d.get("subtotal") instanceof Number) {
                        suma += ((Number) d.get("subtotal")).doubleValue();
                    } else {
                        int cantidad = (d.get("cantidad") instanceof Number) ? ((Number) d.get("cantidad")).intValue() : 1;
                        double precio = (d.get("precio") instanceof Number) ? ((Number) d.get("precio")).doubleValue() : 0.0;
                        suma += (precio * cantidad);
                    }
                }
            }
        }
        return suma;
    }

    private JLabel crearEtiqueta(String texto) {
        JLabel lbl = new JLabel(texto);
        lbl.setForeground(TEXT_MUTED);
        lbl.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        return lbl;
    }

    private void estilizarCampoTexto(JTextField txt) {
        txt.setBackground(BG_INPUT);
        txt.setForeground(TEXT_PRIMARY);
        txt.setCaretColor(TEXT_PRIMARY);
        txt.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(BORDER_COLOR, 1),
                new EmptyBorder(4, 8, 4, 8)
        ));
    }

    private void estilizarCombo(JComboBox<String> cmb) {
        cmb.setBackground(BG_INPUT);
        cmb.setForeground(TEXT_PRIMARY);
        cmb.setFont(new Font("Segoe UI", Font.PLAIN, 13));
    }

    private JButton crearBoton(String texto, Color bg, Color fg) {
        JButton btn = new JButton(texto);
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setFont(new Font("Segoe UI", Font.BOLD, 13));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        return btn;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new FormPedido().setVisible(true));
    }
}