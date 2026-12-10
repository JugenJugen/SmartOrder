package com.mycompany.smartorder.server;

import com.mycompany.smartorder.dao.LogDAO;
import com.mycompany.smartorder.excepciones.DAOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * Prueba del registro de logs en archivo y base de datos, sin necesitar MySQL
 * (el LogDAO se simula). Ejecutar con Run File.
 *
 * @author Elian Rojas
 */
public class PruebaLogs {

    public static void main(String[] args) throws Exception {
        Path log = Files.createTempDirectory("smartorder-logs").resolve("logs").resolve("servidor.log");
        BlockingQueue<String> enBD = new ArrayBlockingQueue<>(10);
        LogDAO bdSimulada = new LogDAO() {
            @Override
            public void registrar(String nivel, String modulo, String accion, Integer idUsuario) throws DAOException {
                enBD.add(nivel + "|" + accion);
                if (accion.contains("falla")) {
                    throw new DAOException("BD caída (simulado)");
                }
            }
        };

        Auditoria.iniciar(log.toString(), bdSimulada);
        Auditoria.info("Prueba", "evento normal");
        Auditoria.registrar("COCINA", "Prueba", "evento que falla en BD", null);
        Auditoria.detener();

        String contenido = Files.readString(log);
        verificar(contenido.contains("INFO | Prueba | evento normal"), "el evento quedó en el archivo");
        verificar(enBD.contains("INFO|evento normal"), "el evento llegó a la BD");
        verificar(contenido.contains("No se guardó en BD"), "si la BD falla, queda anotado en el archivo");
        verificar(enBD.contains("INFO|evento que falla en BD"), "un nivel no válido para la tabla se guarda como INFO");
        System.out.println("PRUEBA DE LOGS EXITOSA\n" + contenido);
    }

    private static void verificar(boolean condicion, String descripcion) {
        if (!condicion) {
            throw new AssertionError("FALLÓ: " + descripcion);
        }
        System.out.println("[OK] " + descripcion);
    }
}
