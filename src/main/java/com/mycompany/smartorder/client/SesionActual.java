package com.mycompany.smartorder.client;

/**
 * Guarda en memoria la sesión del usuario que inició sesión en la pantalla de login.
 * Se usa para abrir el panel de administración sin pedir la contraseña otra vez.
 * No se escribe en disco.
 */
public final class SesionActual {

    private static volatile String usuario;
    private static volatile String contrasena;

    private SesionActual() {
    }

    public static void iniciar(String correo, String clave) {
        usuario = correo;
        contrasena = clave;
    }

    public static boolean activa() {
        return usuario != null && contrasena != null;
    }

    public static String usuario() {
        return usuario;
    }

    public static String contrasena() {
        return contrasena;
    }

    public static void cerrar() {
        usuario = null;
        contrasena = null;
    }
}
