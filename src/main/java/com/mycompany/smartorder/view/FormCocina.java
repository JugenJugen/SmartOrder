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
import com.mycompany.smartorder.excepciones.ConexionException;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public class FormCocina extends JFrame {

    private static final String ESTADO_RECIBIDO = "Recibido";
    private static final String ESTADO_PENDIENTE = "Pendiente";
    private static final String ESTADO_EN_PREPARACION = "En preparación";
    private static final String ESTADO_LISTO = "Listo";
    private static final String ESTADO_ENTREGADO = "Entregado";
    private static final String ESTADO_CANCELADO = "Cancelado";

    private PedidoClienteController controlador;

    private JTabbedPane tabEstadosCocina;
    private JTable tablaPendientes, tablaEnPreparacion, tablaListos, tablaEntregados;
    private DefaultTableModel modeloPendientes, modeloEnPreparacion, modeloListos, modeloEntregados;
    private JButton btnActualizar;
    private JLabel lblResumenCocina;

    private static final Color COLOR_FONDO = new Color(245, 247, 250);
    private static final Color COLOR_BLANCO = Color.WHITE;
    private static final Color COLOR_NARANJA = new Color(230, 126, 34);
    private static final Color COLOR_VERDE = new Color(46, 204, 113);
    private static final Color COLOR_AZUL = new Color(52, 152, 219);
    private static final Color COLOR_ROJO = new Color(192, 57, 43);
    private static final Color COLOR_OSCURO = new Color(33, 43, 54);

    public FormCocina() {
        setTitle("SmartOrder - Estación de Cocina");
        setSize(1040, 660);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());
        setJMenuBar(crearBarraNavegacion(true));
        getContentPane().setBackground(COLOR_FONDO);

        JPanel panelTop = new JPanel(new BorderLayout());
        panelTop.setBackground(COLOR_OSCURO);
        panelTop.setBorder(BorderFactory.createEmptyBorder(12, 18, 12, 18));

        JPanel panelTitulos = new JPanel();
        panelTitulos.setLayout(new BoxLayout(panelTitulos, BoxLayout.Y_AXIS));
        panelTitulos.setBackground(COLOR_OSCURO);

        JLabel lblTitulo = new JLabel("Estación de Cocina");
        lblTitulo.setForeground(COLOR_BLANCO);
        lblTitulo.setFont(new Font("Arial", Font.BOLD, 18));

        lblResumenCocina = new JLabel("Conectando con servidor...");
        lblResumenCocina.setForeground(new Color(200, 210, 220));
        lblResumenCocina.setFont(new Font("Arial", Font.PLAIN, 12));

        panelTitulos.add(lblTitulo);
        panelTitulos.add(Box.createVerticalStrut(2));
        panelTitulos.add(lblResumenCocina);

        btnActualizar = new JButton("Actualizar Pedidos");
        btnActualizar.setBackground(COLOR_NARANJA);
        btnActualizar.setForeground(COLOR_BLANCO);
        btnActualizar.setFont(new Font("Arial", Font.BOLD, 12));
        btnActualizar.setFocusPainted(false);
        btnActualizar.setPreferredSize(new Dimension(165, 36));
        btnActualizar.addActionListener(e -> cargarPedidosEnTablas());

        panelTop.add(panelTitulos, BorderLayout.WEST);
        panelTop.add(btnActualizar, BorderLayout.EAST);
        add(panelTop, BorderLayout.NORTH);

        String[] columnas = {"# de Pedido", "Mesa / Tipo", "Detalle de Productos", "Estado"};

        modeloPendientes = crearModeloNoEditable(columnas);
        modeloEnPreparacion = crearModeloNoEditable(columnas);
        modeloListos = crearModeloNoEditable(columnas);
        modeloEntregados = crearModeloNoEditable(columnas);

        tablaPendientes = estilizarTabla(new JTable(modeloPendientes));
        tablaEnPreparacion = estilizarTabla(new JTable(modeloEnPreparacion));
        tablaListos = estilizarTabla(new JTable(modeloListos));
        tablaEntregados = estilizarTabla(new JTable(modeloEntregados));

        tabEstadosCocina = new JTabbedPane();
        tabEstadosCocina.setFont(new Font("Arial", Font.BOLD, 13));
        tabEstadosCocina.setBackground(COLOR_BLANCO);
        tabEstadosCocina.setBorder(BorderFactory.createEmptyBorder(10, 12, 12, 12));

        tabEstadosCocina.add(
                "Pendientes",
                crearPanelEstado(tablaPendientes, ESTADO_EN_PREPARACION, "Marcar En Preparación", COLOR_NARANJA, true)
        );
        tabEstadosCocina.add(
                "En Preparación",
                crearPanelEstado(tablaEnPreparacion, ESTADO_LISTO, "Marcar Listo", COLOR_AZUL, true)
        );
        tabEstadosCocina.add(
                "Listos",
                crearPanelEstado(tablaListos, ESTADO_ENTREGADO, "Marcar Entregado", COLOR_VERDE, false)
        );

        JPanel panelEntregados = new JPanel(new BorderLayout());
        panelEntregados.setBackground(COLOR_BLANCO);
        panelEntregados.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panelEntregados.add(new JScrollPane(tablaEntregados), BorderLayout.CENTER);
        tabEstadosCocina.add("Entregados", panelEntregados);

        add(tabEstadosCocina, BorderLayout.CENTER);

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                cerrarConexion();
            }
        });

        cargarPedidosEnTablas();
    }

    private synchronized PedidoClienteController obtenerControlador() throws ConexionException {
        if (controlador == null) {
            controlador = new PedidoClienteController("localhost", 5555, "COCINA", 1);
            controlador.setOnEvento(ev -> SwingUtilities.invokeLater(this::cargarPedidosEnTablas));
        }
        return controlador;
    }

    private synchronized void cerrarConexion() {
        if (controlador != null) {
            controlador.cerrar();
            controlador = null;
        }
    }

    private JMenuBar crearBarraNavegacion(boolean esCocina) {
        JMenuBar menuBar = new JMenuBar();
        JMenu menuNavegacion = new JMenu("Cambiar Vista");

        JMenuItem itemCliente = new JMenuItem("Vista Cliente (Pedidos)");
        JMenuItem itemCocina = new JMenuItem("Vista Cocina");
        JMenuItem itemAdmin = new JMenuItem("Vista Administración");

        itemCliente.addActionListener(e -> {
            if (esCocina) {
                cerrarConexion();
                FormClientePedido cliente = new FormClientePedido();
                cliente.setVisible(true);
                cliente.toFront();
                dispose();
            }
        });

        itemCocina.addActionListener(e -> {
            if (!esCocina) {
                FormCocina cocina = new FormCocina();
                cocina.cargarPedidosEnTablas();
                cocina.setVisible(true);
                cocina.toFront();
                dispose();
            }
        });

        itemAdmin.addActionListener(e -> {
            FormAdmin admin = new FormAdmin();
            admin.setVisible(true);
            admin.toFront();
        });

        itemCliente.setEnabled(esCocina);
        itemCocina.setEnabled(!esCocina);

        menuNavegacion.add(itemCliente);
        menuNavegacion.add(itemCocina);
        menuNavegacion.add(itemAdmin);
        menuBar.add(menuNavegacion);
        return menuBar;
    }

    private JTable estilizarTabla(JTable tabla) {
        tabla.setRowHeight(28);
        tabla.setFont(new Font("Arial", Font.PLAIN, 13));
        tabla.getTableHeader().setFont(new Font("Arial", Font.BOLD, 13));
        tabla.getTableHeader().setBackground(new Color(235, 239, 244));
        tabla.getTableHeader().setForeground(COLOR_OSCURO);
        tabla.setGridColor(new Color(225, 230, 236));
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        return tabla;
    }

    private DefaultTableModel crearModeloNoEditable(String[] columnas) {
        return new DefaultTableModel(new Object[][]{}, columnas) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private JPanel crearPanelEstado(JTable tabla, String siguienteEstado, String textoBoton, Color colorBoton, boolean permitirCancelar) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(COLOR_BLANCO);
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        JScrollPane scroll = new JScrollPane(tabla);
        scroll.getViewport().setBackground(COLOR_BLANCO);
        panel.add(scroll, BorderLayout.CENTER);

        JPanel panelSur = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        panelSur.setBackground(COLOR_BLANCO);

        if (permitirCancelar) {
            JButton btnCancelar = new JButton("Cancelar Pedido");
            btnCancelar.setBackground(COLOR_ROJO);
            btnCancelar.setForeground(COLOR_BLANCO);
            btnCancelar.setFont(new Font("Arial", Font.BOLD, 12));
            btnCancelar.setFocusPainted(false);
            btnCancelar.setPreferredSize(new Dimension(150, 35));
            btnCancelar.addActionListener(e -> avanzarEstadoPedido(tabla, ESTADO_CANCELADO));
            panelSur.add(btnCancelar);
        }

        JButton btnAvanzar = new JButton(textoBoton);
        btnAvanzar.setBackground(colorBoton);
        btnAvanzar.setForeground(COLOR_BLANCO);
        btnAvanzar.setFont(new Font("Arial", Font.BOLD, 12));
        btnAvanzar.setFocusPainted(false);
        btnAvanzar.setPreferredSize(new Dimension(190, 35));
        btnAvanzar.addActionListener(e -> avanzarEstadoPedido(tabla, siguienteEstado));
        panelSur.add(btnAvanzar);

        panel.add(panelSur, BorderLayout.SOUTH);

        return panel;
    }

    private void avanzarEstadoPedido(JTable tabla, String siguienteEstado) {
        int fila = tabla.getSelectedRow();
        if (fila == -1) {
            JOptionPane.showMessageDialog(
                    this,
                    "Seleccione un pedido de la tabla para cambiar su estado.",
                    "Aviso",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        int idPedido = Integer.parseInt(tabla.getValueAt(fila, 0).toString());

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                obtenerControlador().actualizarEstado(idPedido, siguienteEstado);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    FormAuditoriaLogs.registrarEvento(
                            "COCINA",
                            "Cocina",
                            "Pedido #" + idPedido + " cambió a estado: " + siguienteEstado
                    );
                    cargarPedidosEnTablas();
                } catch (Exception ex) {
                    Throwable causa = (ex.getCause() != null) ? ex.getCause() : ex;
                    JOptionPane.showMessageDialog(
                            FormCocina.this,
                            "Error al actualizar el estado vía servidor:\n" + causa.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
            }
        }.execute();
    }

    public void cargarPedidosEnTablas() {
        if (modeloPendientes == null || modeloEnPreparacion == null
                || modeloListos == null || modeloEntregados == null) {
            return;
        }

        new SwingWorker<List<?>, Void>() {
            @Override
            protected List<?> doInBackground() throws Exception {
                return obtenerControlador().listarPedidos();
            }

            @Override
            protected void done() {
                List pedidos = new ArrayList();
                boolean falloSrv = false;
                String mensajeError = "";

                try {
                    Object raw = get();
                    if (raw instanceof List) {
                        for (Object item : (List) raw) {
                            if (item instanceof Map) {
                                pedidos.add(item);
                            }
                        }
                    }
                } catch (Exception ex) {
                    falloSrv = true;
                    Throwable causa = (ex.getCause() != null) ? ex.getCause() : ex;
                    mensajeError = (causa.getMessage() != null) ? causa.getMessage() : ex.getMessage();
                }

                modeloPendientes.setRowCount(0);
                modeloEnPreparacion.setRowCount(0);
                modeloListos.setRowCount(0);
                modeloEntregados.setRowCount(0);

                for (Object obj : pedidos) {
                    if (!(obj instanceof Map)) {
                        continue;
                    }
                    Map p = (Map) obj;
                    int id = (p.get("id") instanceof Number) ? ((Number) p.get("id")).intValue() : 0;
                    String estado = p.get("estado") != null ? String.valueOf(p.get("estado")).trim() : ESTADO_RECIBIDO;
                    String tipoPedido = p.get("tipoPedido") != null && !String.valueOf(p.get("tipoPedido")).isBlank()
                            ? String.valueOf(p.get("tipoPedido")).trim()
                            : "Local";

                    Object mesaObj = p.get("mesa");
                    int numMesa = (mesaObj instanceof Number) ? ((Number) mesaObj).intValue() : 0;
                    String textoMesa = (numMesa > 0)
                            ? "Mesa #" + String.format("%02d", numMesa) + " (" + tipoPedido + ")"
                            : "Sin mesa (" + tipoPedido + ")";

                    String textoDetalle = construirDetalle(p);

                    Object[] fila = {id, textoMesa, textoDetalle, estado};

                    if (ESTADO_RECIBIDO.equalsIgnoreCase(estado) || ESTADO_PENDIENTE.equalsIgnoreCase(estado)) {
                        modeloPendientes.addRow(fila);
                    } else if ("En preparación".equalsIgnoreCase(estado) || "En preparacion".equalsIgnoreCase(estado)) {
                        modeloEnPreparacion.addRow(fila);
                    } else if (ESTADO_LISTO.equalsIgnoreCase(estado)) {
                        modeloListos.addRow(fila);
                    } else if (ESTADO_ENTREGADO.equalsIgnoreCase(estado)) {
                        modeloEntregados.addRow(fila);
                    }
                }

                if (lblResumenCocina != null) {
                    if (falloSrv) {
                        lblResumenCocina.setText("Error al consultar servidor: " + mensajeError);
                    } else {
                        lblResumenCocina.setText("Pedidos registrados: " + pedidos.size());
                    }
                }
            }
        }.execute();
    }

    private String construirDetalle(Map pedido) {
        Object itemsObj = pedido.get("items");
        if (!(itemsObj instanceof List)) {
            itemsObj = pedido.get("detalles");
        }

        StringBuilder sb = new StringBuilder();
        if (itemsObj instanceof List) {
            for (Object item : (List) itemsObj) {
                if (item instanceof Map) {
                    Map m = (Map) item;
                    Object prodObj = m.get("producto") != null ? m.get("producto") : m.get("nombre");
                    String nombreProd = prodObj != null ? String.valueOf(prodObj) : "Producto";
                    int cantidad = (m.get("cantidad") instanceof Number) ? ((Number) m.get("cantidad")).intValue() : 1;
                    String obs = m.get("observacion") != null ? String.valueOf(m.get("observacion")).trim() : "";

                    sb.append(cantidad).append("x ").append(nombreProd);
                    if (!obs.isBlank()) {
                        sb.append(" [").append(obs).append("]");
                    }
                    sb.append(" | ");
                }
            }
        }

        String detalle = sb.length() > 3 ? sb.substring(0, sb.length() - 3) : "";
        Object obsGeneral = pedido.get("observacion");
        if (obsGeneral != null && !String.valueOf(obsGeneral).isBlank()) {
            detalle = detalle.isEmpty()
                    ? "Obs: " + String.valueOf(obsGeneral).trim()
                    : detalle + " (" + String.valueOf(obsGeneral).trim() + ")";
        }
        return detalle;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new FormCocina().setVisible(true));
    }
}