package com.mycompany.smartorder.seguridad;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Hash y verificación de contraseñas con BCrypt (incluye sal aleatoria).
 * Mismo enfoque que la clase BCryptUtil del profesor (Clase 12).
 *
 * @author Seguridad en acceso a datos
 */
public final class BCryptUtil {

    /** Costo del algoritmo: 12 es un buen balance entre seguridad y tiempo de respuesta. */
    private static final int COSTO = 12;

    private BCryptUtil() {
    }

    /** Genera el hash BCrypt de un texto plano. Nunca guardar la contraseña sin hash. */
    public static String generarHash(String textoPlano) {
        if (textoPlano == null || textoPlano.isEmpty()) {
            throw new IllegalArgumentException("El texto a cifrar no puede estar vacío.");
        }
        return BCrypt.hashpw(textoPlano, BCrypt.gensalt(COSTO));
    }

    /** Compara un texto plano contra un hash. Devuelve false si el hash está mal formado. */
    public static boolean verificar(String textoPlano, String hash) {
        if (textoPlano == null || hash == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(textoPlano, hash);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
