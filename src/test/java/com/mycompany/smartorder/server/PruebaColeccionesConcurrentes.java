package com.mycompany.smartorder.server;

import com.mycompany.smartorder.client.ClientConnector;
import com.mycompany.smartorder.dao.MesaDAO;
import com.mycompany.smartorder.dao.PedidoDAO;
import com.mycompany.smartorder.model.Mesa;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;

/** Ejecutar como Run File. Usa sockets reales y un DAO de mesas simulado. */
public class PruebaColeccionesConcurrentes {
    public static void main(String[] args) throws Exception {
        RegistroConexiones registro = new RegistroConexiones();
        MesaDAO mesas = new MesaDAO() {
            @Override public List<Mesa> listar() { return List.of(); }
        };
        ExecutorService pool = Executors.newFixedThreadPool(3);
        try (ServerSocket socket = new ServerSocket(0, 20, InetAddress.getLoopbackAddress())) {
            Thread servidor = new Thread(() -> {
                try { Servidor.escuchar(socket, new PedidoDAO(), mesas, registro); }
                catch (java.io.IOException e) {
                    if (!socket.isClosed()) throw new RuntimeException(e);
                }
            });
            servidor.setDaemon(true);
            servidor.start();
            int puerto = socket.getLocalPort();
            CyclicBarrier inicio = new CyclicBarrier(3);
            Future<ClientConnector> f1 = pool.submit(() -> conectar(puerto, "MESA", 1, inicio));
            Future<ClientConnector> f2 = pool.submit(() -> conectar(puerto, "MESA", 2, inicio));
            Future<ClientConnector> f3 = pool.submit(() -> conectar(puerto, "BARRA", 1, inicio));
            try (ClientConnector c1 = f1.get(10, TimeUnit.SECONDS);
                 ClientConnector c2 = f2.get(10, TimeUnit.SECONDS);
                 ClientConnector c3 = f3.get(10, TimeUnit.SECONDS)) {
                verificar(registro.cantidadActivas() == 3, "Se esperaban tres conexiones");
                verificar(new HashSet<>(registro.instantanea().values()).equals(
                        Set.of("MESA 1", "MESA 2", "BARRA 1")), "Identidades incorrectas");
                System.out.println("OK: tres conexiones registradas sin pérdida de datos");
                c1.close();
                esperarCantidad(registro, 2);
                verificar(c2.enviar("obtenerMesas").isSuccess(), "Mesa 2 dejó de responder");
                verificar(c3.enviar("obtenerMesas").isSuccess(), "Barra dejó de responder");
                System.out.println("OK: se desconectó una mesa; las otras dos siguen funcionando");
                socket.close();
                servidor.join(5000);
                verificar(!servidor.isAlive(), "El servidor no terminó");
                esperarCantidad(registro, 0);
                System.out.println("OK: registro vacío al detener el servidor");
            }
        } finally {
            pool.shutdownNow();
        }
        System.out.println("PRUEBA DE COLECCIONES CONCURRENTES EXITOSA");
    }

    private static ClientConnector conectar(int puerto, String tipo, int numero,
            CyclicBarrier inicio) throws Exception {
        inicio.await(5, TimeUnit.SECONDS);
        ClientConnector c = new ClientConnector(InetAddress.getLoopbackAddress().getHostAddress(), puerto);
        try {
            c.conectarComoPunto(tipo, numero);
            return c;
        } catch (Exception e) {
            c.close();
            throw e;
        }
    }

    private static void esperarCantidad(RegistroConexiones registro, int cantidad) throws Exception {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (registro.cantidadActivas() != cantidad && System.nanoTime() < limite) {
            Thread.sleep(20);
        }
        verificar(registro.cantidadActivas() == cantidad, "Cantidad incorrecta de conexiones");
    }

    private static void verificar(boolean condicion, String mensaje) {
        if (!condicion) throw new AssertionError(mensaje);
    }
}

