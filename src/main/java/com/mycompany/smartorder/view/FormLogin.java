/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.smartorder.view;

/**
 *
 * @author angel
 */
import com.mycompany.smartorder.controller.LoginController;
import com.mycompany.smartorder.client.SesionActual;
import com.mycompany.smartorder.excepciones.ConexionException;
import com.mycompany.smartorder.model.Usuario;
import java.awt.*;
import java.util.Arrays;
import javax.swing.*;

public class FormLogin extends JFrame {

    private final JTextField txtEmail;
    private final JPasswordField txtContrasena;
    private final JButton btnIniciarSesion;
    private final LoginController loginController;

    public FormLogin() {
        this.loginController = new LoginController();

        setTitle("SmartOrder - Iniciar Sesión");
        setSize(800, 550);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel panelFondo = new JPanel();
        panelFondo.setBackground(new Color(33, 43, 54));
        panelFondo.setLayout(new GridBagLayout());

        JPanel tarjetaBlanca = new JPanel();
        tarjetaBlanca.setBackground(Color.WHITE);
        tarjetaBlanca.setPreferredSize(new Dimension(420, 360));
        tarjetaBlanca.setLayout(null);

        JLabel lblTitulo = new JLabel("Bienvenido/a");
        lblTitulo.setFont(new Font("Arial", Font.BOLD, 22));
        lblTitulo.setBounds(140, 30, 150, 30);
        tarjetaBlanca.add(lblTitulo);

        JLabel lblSub = new JLabel("Por favor, iniciar sesión para continuar");
        lblSub.setFont(new Font("Arial", Font.PLAIN, 12));
        lblSub.setForeground(Color.GRAY);
        lblSub.setBounds(105, 60, 220, 20);
        tarjetaBlanca.add(lblSub);

        JLabel lblEmail = new JLabel("Email o Usuario");
        lblEmail.setFont(new Font("Arial", Font.PLAIN, 11));
        lblEmail.setForeground(Color.DARK_GRAY);
        lblEmail.setBounds(50, 100, 150, 20);
        tarjetaBlanca.add(lblEmail);

        txtEmail = new JTextField();
        txtEmail.setBounds(50, 120, 320, 35);
        tarjetaBlanca.add(txtEmail);

        JLabel lblPass = new JLabel("Contraseña");
        lblPass.setFont(new Font("Arial", Font.PLAIN, 11));
        lblPass.setForeground(Color.DARK_GRAY);
        lblPass.setBounds(50, 170, 150, 20);
        tarjetaBlanca.add(lblPass);

        txtContrasena = new JPasswordField();
        txtContrasena.setBounds(50, 190, 320, 35);
        tarjetaBlanca.add(txtContrasena);

        txtContrasena.addActionListener(e -> validarAcceso());

        btnIniciarSesion = new JButton("Iniciar Sesión");
        btnIniciarSesion.setBackground(new Color(230, 126, 34));
        btnIniciarSesion.setForeground(Color.WHITE);
        btnIniciarSesion.setFont(new Font("Arial", Font.BOLD, 13));
        btnIniciarSesion.setFocusPainted(false);
        btnIniciarSesion.setBounds(50, 255, 320, 40);
        tarjetaBlanca.add(btnIniciarSesion);

        btnIniciarSesion.addActionListener(e -> validarAcceso());

        panelFondo.add(tarjetaBlanca);
        add(panelFondo);
    }

    private void validarAcceso() {
        String usuario = txtEmail.getText().trim();
        char[] rawPassword = txtContrasena.getPassword();
        String password = new String(rawPassword).trim();
        Arrays.fill(rawPassword, '\0');

        if (usuario.isEmpty() || password.isEmpty()) {
            JOptionPane.showMessageDialog(
                    this,
                    "Por favor, complete todos los campos.",
                    "Advertencia",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        btnIniciarSesion.setEnabled(false);
        txtContrasena.setText("");

        new SwingWorker<LoginController.ResultadoLogin, Void>() {
            private Exception errorConexion;

            @Override
            protected LoginController.ResultadoLogin doInBackground() {
                try {
                    return loginController.autenticar(usuario, password);
                } catch (Exception ex) {
                    errorConexion = ex;
                    return null;
                }
            }

            @Override
            protected void done() {
                btnIniciarSesion.setEnabled(true);
                if (errorConexion != null) {
                    FormAuditoriaLogs.registrarEvento("ERROR", "Login", "Fallo de conexión para usuario: " + usuario);
                    JOptionPane.showMessageDialog(
                            FormLogin.this,
                            "No se pudo conectar con el servidor:\n" + errorConexion.getMessage(),
                            "Error de conexión",
                            JOptionPane.ERROR_MESSAGE
                    );
                    return;
                }

                try {
                    LoginController.ResultadoLogin resultado = get();
                    if (resultado != null && resultado.isOk() && resultado.getUsuario() != null) {
                        Usuario autenticado = resultado.getUsuario();
                        FormAuditoriaLogs.registrarEvento("INFO", "Login", "Acceso vía servidor: " + autenticado.getNombre());
                        SesionActual.iniciar(usuario, password);
                        abrirVistaPorRol(autenticado.getRol(), "Bienvenido/a " + autenticado.getNombre() + ".");
                    } else {
                        String msg = (resultado != null && resultado.getMensaje() != null)
                                ? resultado.getMensaje()
                                : "Credenciales incorrectas o usuario inactivo.";
                        FormAuditoriaLogs.registrarEvento("ERROR", "Login", "Intento fallido para usuario: " + usuario);
                        JOptionPane.showMessageDialog(
                                FormLogin.this,
                                msg,
                                "Error de autenticación",
                                JOptionPane.ERROR_MESSAGE
                        );
                    }
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(
                            FormLogin.this,
                            "Error al procesar la respuesta:\n" + ex.getMessage(),
                            "Error",
                            JOptionPane.ERROR_MESSAGE
                    );
                }
            }
        }.execute();
    }

    private void abrirVistaPorRol(String rol, String mensajeBienvenida) {
        JOptionPane.showMessageDialog(
                this,
                "¡Acceso concedido! " + mensajeBienvenida,
                "Éxito",
                JOptionPane.INFORMATION_MESSAGE
        );

        String rolNormalizado = (rol != null) ? rol.trim().toLowerCase() : "";

        if (rolNormalizado.contains("admin")) {
            FormAdmin vistaAdmin = new FormAdmin();
            vistaAdmin.setVisible(true);
        } else if (rolNormalizado.contains("cocina")) {
            FormCocina vistaCocina = new FormCocina();
            vistaCocina.cargarPedidosEnTablas();
            vistaCocina.setVisible(true);
        } else {
            FormClientePedido vistaCliente = new FormClientePedido();
            vistaCliente.setVisible(true);
        }

        this.dispose();
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            new FormLogin().setVisible(true);
        });
    }
}
