package com.mycompany.smartorder.client;

import com.mycompany.smartorder.excepciones.ConexionException;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 *
 * @author joshar
 */
public class ClientConnector implements AutoCloseable {

    private static final long TIMEOUT_SEGUNDOS = 15L;

    private Socket socket;
    private ObjectOutputStream out;
    private ObjectInputStream in;

    private final Map<String, CompletableFuture<Response>> pendientes = new ConcurrentHashMap<>();
    private volatile Consumer<Response> onEvento = r -> {};
    private volatile boolean activo = true;

    public ClientConnector(String host, int port) throws ConexionException {
        try {
            this.socket = new Socket(host, port);
            this.out = new ObjectOutputStream(this.socket.getOutputStream());
            this.out.flush();
            this.in = new ObjectInputStream(this.socket.getInputStream());
        } catch (IOException e) {
            close();
            throw new ConexionException("No se pudo conectar a " + host + ":" + port, e);
        }

        Thread lector = new Thread(this::escuchar, "lector-servidor");
        lector.setDaemon(true);
        lector.start();
    }

    public void setOnEvento(Consumer<Response> listener) {
        this.onEvento = (listener != null) ? listener : r -> {};
    }

    public Response conectarComoPunto(String tipo, int numero) throws ConexionException {
        Map<String, Object> p = new HashMap<>();
        p.put("tipo", tipo);
        p.put("numero", numero);
        Response r = enviar("conectar", p);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        return r;
    }

    public Response enviar(String action) throws ConexionException {
        return enviar(action, new HashMap<>());
    }

    public Response enviar(String action, Map<String, Object> payload) throws ConexionException {
        String id = UUID.randomUUID().toString();
        Map<String, Object> datos = (payload != null) ? payload : new HashMap<>();
        return enviar(new Request(id, action, datos));
    }

    public Response enviar(Request req) throws ConexionException {
        if (req == null) {
            throw new ConexionException("La solicitud no puede ser nula");
        }
        if (!activo) {
            throw new ConexionException("La conexión con el servidor está cerrada");
        }

        String id = (req.getRequestId() == null || req.getRequestId().isBlank())
                ? UUID.randomUUID().toString()
                : req.getRequestId();
        req.setRequestId(id);

        Map<String, Object> payload = (req.getPayload() != null) ? req.getPayload() : new HashMap<>();
        req.setPayload(payload);

        CompletableFuture<Response> futuro = new CompletableFuture<>();
        pendientes.put(id, futuro);

        try {
            synchronized (out) {
                out.writeObject(req);
                out.flush();
            }
            return futuro.get(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new ConexionException("El servidor no respondió a '" + req.getAction() + "'", e);
        } catch (ExecutionException e) {
            Throwable causa = (e.getCause() != null) ? e.getCause() : e;
            throw new ConexionException("Error de conexión: " + causa.getMessage(), causa);
        } catch (IOException e) {
            activo = false;
            throw new ConexionException("Error al enviar '" + req.getAction() + "'", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ConexionException("Operación interrumpida", e);
        } finally {
            pendientes.remove(id);
        }
    }

    public void escuchar() {
        try {
            while (activo) {
                Object obj = in.readObject();
                if (!(obj instanceof Response)) {
                    continue;
                }

                Response r = (Response) obj;
                if (r.getRequestId() == null) {
                    onEvento.accept(r);
                } else {
                    CompletableFuture<Response> f = pendientes.remove(r.getRequestId());
                    if (f != null) {
                        f.complete(r);
                    }
                }
            }
        } catch (Exception e) {
            if (activo) {
                System.err.println("Conexión perdida: " + e.getMessage());
            }
        } finally {
            activo = false;
            pendientes.values().forEach(f ->
                    f.completeExceptionally(new IOException("Conexión cerrada")));
            pendientes.clear();
        }
    }

    public void cerrar() {
        close();
    }

    @Override
    public void close() {
        activo = false;
        try {
            if (out != null) {
                out.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (in != null) {
                in.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (socket != null && !socket.isClosed()) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
    }
}
