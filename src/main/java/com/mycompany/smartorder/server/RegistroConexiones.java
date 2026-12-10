package com.mycompany.smartorder.server;

import java.io.IOException;
import java.net.Socket;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Registro compartido por los hilos de un servidor, no por toda la JVM. */
public final class RegistroConexiones {
    private final ConcurrentHashMap<Socket, String> conexiones = new ConcurrentHashMap<>();

    void registrar(Socket socket) {
        conexiones.putIfAbsent(socket, "sin identificar");
    }

    void identificar(Socket socket, String identidad) {
        // replace no vuelve a insertar una conexión ya eliminada.
        conexiones.replace(socket, identidad);
    }

    void eliminar(Socket socket) {
        conexiones.remove(socket);
    }

    public int cantidadActivas() {
        return conexiones.size();
    }

    /** Copia no modificable; durante cambios simultáneos es una vista aproximada. */
    public Map<Socket, String> instantanea() {
        return Map.copyOf(conexiones);
    }

    /** Solo llamar cuando el servidor dejó de aceptar nuevas conexiones. */
    void cerrarTodas() {
        conexiones.forEach((socket, identidad) -> {
            try {
                socket.close();
            } catch (IOException e) {
                System.err.println("No se pudo cerrar una conexión: " + e.getMessage());
            } finally {
                eliminar(socket);
            }
        });
    }
}
