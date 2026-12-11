package com.mycompany.smartorder.server;

import com.mycompany.smartorder.dao.ConexionBD;
import com.mycompany.smartorder.dao.LogDAO;
import com.mycompany.smartorder.dao.MesaDAO;
import com.mycompany.smartorder.dao.PedidoDAO;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Servidor concurrente SmartOrder. Uso académico local. */
public class Servidor {
    public static final int PUERTO = 5555;
    public static final String ARCHIVO_LOG = "logs/smartorder_servidor.log";

    public static void main(String[] args) {
        ConfiguracionServidor cfg = ConfiguracionServidor.cargarODefecto();
        if (!ConexionBD.probarConexion()) {
            System.err.println("Base de datos no disponible. Revise db.properties.");
            // Sin BD solo queda el archivo.
            Auditoria.iniciar(cfg.getArchivoLog(), null);
            Auditoria.error("Servidor", "Arranque cancelado: no hay conexión con la base de datos");
            Auditoria.detener();
            return;
        }
        // Auditoría: archivo logs/smartorder_servidor.log + tabla logs_sistema.
        Auditoria.iniciar(cfg.getArchivoLog(), new LogDAO());
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            Auditoria.info("Servidor", "Servidor detenido");
            Auditoria.detener();
        }, "apagado"));
        // Solo localhost: no exponer la serialización Java a Internet.
        try (ServerSocket servidor = new ServerSocket(cfg.getPuerto(), 50,
                InetAddress.getByName("127.0.0.1"))) {
            Auditoria.info("Servidor", "Servidor iniciado en puerto " + cfg.getPuerto());
            escuchar(servidor, new PedidoDAO(), new MesaDAO(), new RegistroConexiones(),
                    cfg.getMaxConexiones(), cfg.getTimeoutSegundos());
        } catch (IOException e) {
            System.err.println("Error del servidor: " + e.getMessage());
            Auditoria.error("Servidor", "Error de E/S del servidor: " + e.getMessage());
        }
    }

    static void escuchar(ServerSocket servidor, PedidoDAO pedidos, MesaDAO mesas)
            throws IOException {
        escuchar(servidor, pedidos, mesas, new RegistroConexiones());
    }

    static void escuchar(ServerSocket servidor, PedidoDAO pedidos, MesaDAO mesas,
            RegistroConexiones conexiones) throws IOException {
        escuchar(servidor, pedidos, mesas, conexiones, 20, 60);
    }

    static void escuchar(ServerSocket servidor, PedidoDAO pedidos, MesaDAO mesas,
            RegistroConexiones conexiones, int maxConexiones, int timeoutSegundos) throws IOException {
        // Cada conexión recibe su propia tarea Runnable, hasta maxConexiones sesiones simultáneas.
        ExecutorService pool = new ThreadPoolExecutor(0, maxConexiones, timeoutSegundos, TimeUnit.SECONDS,
                new SynchronousQueue<>(), Executors.defaultThreadFactory());
        System.out.println("SmartOrder escuchando en puerto " + servidor.getLocalPort());
        try {
            while (!servidor.isClosed()) {
                Socket cliente = servidor.accept();
                conexiones.registrar(cliente);
                try {
                    pool.execute(new ManejadorCliente(cliente, pedidos, mesas, conexiones));
                } catch (RejectedExecutionException e) {
                    conexiones.eliminar(cliente);
                    cliente.close();
                    System.err.println("Servidor ocupado: conexión rechazada");
                    Auditoria.advertencia("Servidor", "Conexión rechazada: servidor lleno");
                }
            }
        } finally {
            conexiones.cerrarTodas();
            pool.shutdownNow();
        }
    }
}
