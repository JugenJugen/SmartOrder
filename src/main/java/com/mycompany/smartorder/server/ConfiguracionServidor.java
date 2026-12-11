package com.mycompany.smartorder.server;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Configuración del servidor. Es un objeto Serializable que se guarda en disco
 * con serialización Java en config/servidor.ser.
 * Al arrancar, el servidor lee este archivo; si no existe o está dañado, usa
 * valores por defecto y vuelve a guardarlo.
 */
public class ConfiguracionServidor implements Serializable {

    private static final long serialVersionUID = 1L;
    public static final String ARCHIVO = "config/servidor.ser";
    private static final Logger LOG = Logger.getLogger(ConfiguracionServidor.class.getName());

    private final int puerto;
    private final int maxConexiones;
    private final String archivoLog;
    private final int timeoutSegundos;

    public ConfiguracionServidor() {
        this(5555, 20, "logs/smartorder_servidor.log", 60);
    }

    public ConfiguracionServidor(int puerto, int maxConexiones, String archivoLog, int timeoutSegundos) {
        if (puerto < 1024 || puerto > 65535) {
            throw new IllegalArgumentException("El puerto debe estar entre 1024 y 65535.");
        }
        if (maxConexiones < 1 || maxConexiones > 200) {
            throw new IllegalArgumentException("El máximo de conexiones debe estar entre 1 y 200.");
        }
        if (timeoutSegundos < 1) {
            throw new IllegalArgumentException("El timeout debe ser de al menos 1 segundo.");
        }
        if (archivoLog == null || archivoLog.isBlank()) {
            throw new IllegalArgumentException("Debe indicar un archivo de log.");
        }
        this.puerto = puerto;
        this.maxConexiones = maxConexiones;
        this.archivoLog = archivoLog;
        this.timeoutSegundos = timeoutSegundos;
    }

    public int getPuerto() {
        return puerto;
    }

    public int getMaxConexiones() {
        return maxConexiones;
    }

    public String getArchivoLog() {
        return archivoLog;
    }

    public int getTimeoutSegundos() {
        return timeoutSegundos;
    }

    /** Lee la configuración guardada; si falta o está dañada, crea una con valores por defecto. */
    public static ConfiguracionServidor cargarODefecto() {
        File archivo = new File(ARCHIVO);
        if (archivo.exists()) {
            try (ObjectInputStream in = new ObjectInputStream(
                    new BufferedInputStream(new FileInputStream(archivo)))) {
                Object objeto = in.readObject();
                if (objeto instanceof ConfiguracionServidor configuracion) {
                    return configuracion;
                }
                LOG.warning("El archivo de configuración no tiene el tipo esperado. Se usan valores por defecto.");
            } catch (IOException | ClassNotFoundException e) {
                LOG.log(Level.WARNING, "Configuración dañada. Se usan valores por defecto.", e);
            }
        }
        ConfiguracionServidor porDefecto = new ConfiguracionServidor();
        porDefecto.guardar();
        return porDefecto;
    }

    /** Guarda esta configuración en config/servidor.ser. */
    public void guardar() {
        File archivo = new File(ARCHIVO);
        File carpeta = archivo.getParentFile();
        if (carpeta != null) {
            carpeta.mkdirs();
        }
        try (ObjectOutputStream out = new ObjectOutputStream(
                new BufferedOutputStream(new FileOutputStream(archivo)))) {
            out.writeObject(this);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "No se pudo guardar la configuración del servidor.", e);
        }
    }
}
