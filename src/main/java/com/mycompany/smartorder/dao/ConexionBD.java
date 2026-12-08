package com.mycompany.smartorder.dao;

import com.mycompany.smartorder.excepciones.DAOException;
import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Punto único para obtener conexiones JDBC a smartorder_db (MySQL).
 *
 * Seguridad: las credenciales NO están escritas en el código ni en db.properties.
 * Se leen en este orden:
 *   1. Variables de entorno: SMARTORDER_DB_URL, SMARTORDER_DB_USUARIO, SMARTORDER_DB_CONTRASENA
 *   2. db.properties (src/main/resources), solo para URL y usuario por defecto.
 *
 * @author Elian Rojas
 */
public final class ConexionBD {

    private static final Logger LOG = Logger.getLogger(ConexionBD.class.getName());
    private static final String URL;
    private static final String USUARIO;
    private static final String CONTRASENA;

    static {
        Properties props = new Properties();
        try (InputStream in = ConexionBD.class.getResourceAsStream("/db.properties")) {
            if (in != null) {
                props.load(in);
            } else {
                LOG.warning("No se encontró /db.properties en el classpath; se usan valores por defecto.");
            }
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Error al leer db.properties", e);
        }
        URL = obtener("SMARTORDER_DB_URL",
                props.getProperty("db.url",
                        "jdbc:mysql://127.0.0.1:3306/smartorder_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC")).trim();
        USUARIO = obtener("SMARTORDER_DB_USUARIO",
                props.getProperty("db.usuario", "smartorder_app")).trim();
        // La contraseña NO se recorta con trim(): un espacio puede ser parte de ella.
        CONTRASENA = obtener("SMARTORDER_DB_CONTRASENA", props.getProperty("db.contrasena", ""));

        if (CONTRASENA.isEmpty()) {
            LOG.severe("No hay contraseña de BD configurada. Defina SMARTORDER_DB_CONTRASENA.");
        }
    }

    private ConexionBD() {
    }

    /** Devuelve SIEMPRE una conexión nueva; úsela con try-with-resources. */
    public static Connection getConexion() throws DAOException {
        try {
            return DriverManager.getConnection(URL, USUARIO, CONTRASENA);
        } catch (SQLException e) {
            // Se registra el detalle en el log, pero el mensaje para el usuario es genérico.
            LOG.log(Level.SEVERE, "Fallo al abrir conexión JDBC hacia: " + URL, e);
            throw new DAOException("No se pudo conectar a la base de datos.", e);
        }
    }

    public static boolean probarConexion() {
        try (Connection con = getConexion()) {
            return con.isValid(3);
        } catch (DAOException | SQLException e) {
            LOG.log(Level.WARNING, "Prueba de conexión a la base de datos fallida", e);
            return false;
        }
    }

    private static String obtener(String variable, String porDefecto) {
        String valor = System.getenv(variable);
        return (valor != null && !valor.isEmpty()) ? valor : porDefecto;
    }
}
