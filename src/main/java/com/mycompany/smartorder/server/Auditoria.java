package com.mycompany.smartorder.server;

import com.mycompany.smartorder.dao.LogDAO;
import com.mycompany.smartorder.excepciones.DAOException;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Auditoría del servidor: cada evento se escribe en un archivo de texto
 * (logs/smartorder_servidor.log) y en la tabla logs_sistema.
 *
 * Los hilos que atienden clientes solo encolan el evento en una
 * LinkedBlockingQueue (colección concurrente); un único hilo "auditoria"
 * hace la escritura. Así un disco o una BD lenta no frena los pedidos,
 * y si la BD falla el evento queda igual en el archivo.
 *
 * @author Elian Rojas
 */
public final class Auditoria {

    public static final String INFO = "INFO";
    public static final String ADVERTENCIA = "ADVERTENCIA";
    public static final String ERROR = "ERROR";

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Evento FIN = new Evento(null, null, null, null, null);

    private static volatile Auditoria instancia;

    private final BlockingQueue<Evento> cola = new LinkedBlockingQueue<>(10_000);
    private final AtomicLong descartados = new AtomicLong();
    private final Path archivo;
    private final LogDAO logDAO;
    private final Thread escritor;

    private Auditoria(Path archivo, LogDAO logDAO) {
        this.archivo = archivo;
        this.logDAO = logDAO;
        this.escritor = new Thread(this::procesar, "auditoria");
        this.escritor.setDaemon(true);
        this.escritor.start();
    }

    /** Arranca la auditoría. logDAO puede ser null para registrar solo en archivo. */
    public static synchronized void iniciar(String rutaArchivo, LogDAO logDAO) {
        if (instancia == null) {
            instancia = new Auditoria(Paths.get(rutaArchivo), logDAO);
        }
    }

    /** Vacía la cola y detiene el hilo escritor (se llama al apagar el servidor). */
    public static synchronized void detener() {
        Auditoria a = instancia;
        if (a == null) {
            return;
        }
        instancia = null;
        a.cola.offer(FIN);
        try {
            a.escritor.join(TimeUnit.SECONDS.toMillis(5));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public static void info(String modulo, String accion) {
        registrar(INFO, modulo, accion, null);
    }

    public static void advertencia(String modulo, String accion) {
        registrar(ADVERTENCIA, modulo, accion, null);
    }

    public static void error(String modulo, String accion) {
        registrar(ERROR, modulo, accion, null);
    }

    public static void registrar(String nivel, String modulo, String accion, Integer idUsuario) {
        Auditoria a = instancia;
        String fecha = LocalDateTime.now().format(FORMATO);
        Evento ev = new Evento(fecha, normalizarNivel(nivel), recortar(modulo, 50), recortar(accion, 255), idUsuario);
        if (a == null) {
            // Auditoría no iniciada (p. ej. en pruebas): al menos queda en consola.
            System.out.println(ev.comoLinea());
            return;
        }
        if (!a.cola.offer(ev)) {
            a.descartados.incrementAndGet();
        }
    }

    private void procesar() {
        try {
            while (true) {
                Evento ev = cola.take();
                if (ev == FIN) {
                    break;
                }
                escribirArchivo(ev.comoLinea());
                if (logDAO != null) {
                    try {
                        logDAO.registrar(ev.nivel, ev.modulo, ev.accion, ev.idUsuario);
                    } catch (DAOException e) {
                        escribirArchivo(ev.fecha + " | ADVERTENCIA | Auditoria | No se guardó en BD: " + e.getMessage());
                    }
                }
                long perdidos = descartados.getAndSet(0);
                if (perdidos > 0) {
                    escribirArchivo(ev.fecha + " | ADVERTENCIA | Auditoria | Cola llena, eventos descartados: " + perdidos);
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void escribirArchivo(String linea) {
        try {
            Path carpeta = archivo.toAbsolutePath().getParent();
            if (carpeta != null) {
                Files.createDirectories(carpeta);
            }
            try (BufferedWriter bw = Files.newBufferedWriter(archivo, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
                bw.write(linea);
                bw.newLine();
            }
        } catch (IOException e) {
            System.err.println("No se pudo escribir el log de auditoría: " + e.getMessage());
            System.err.println(linea);
        }
    }

    /** La tabla logs_sistema solo acepta INFO, ADVERTENCIA o ERROR. */
    static String normalizarNivel(String nivel) {
        if (nivel == null) {
            return INFO;
        }
        String n = nivel.trim().toUpperCase();
        if (n.equals("WARN") || n.equals("WARNING")) {
            return ADVERTENCIA;
        }
        return (n.equals(ADVERTENCIA) || n.equals(ERROR)) ? n : INFO;
    }

    private static String recortar(String texto, int max) {
        String t = (texto == null || texto.isBlank()) ? "-" : texto.replaceAll("[\\r\\n]+", " ").trim();
        return t.length() <= max ? t : t.substring(0, max);
    }

    private record Evento(String fecha, String nivel, String modulo, String accion, Integer idUsuario) {
        String comoLinea() {
            return fecha + " | " + nivel + " | " + modulo + " | " + accion;
        }
    }
}
