package com.mycompany.smartorder.dao;

import com.mycompany.smartorder.excepciones.DAOException;
import com.mycompany.smartorder.model.Usuario;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * CRUD de usuarios y autenticación.
 * Las contraseñas se guardan como hash SHA-256, nunca en texto plano.
 *
 * @author Elian Rojas
 */
public class UsuarioDAO implements CrudDAO<Usuario> {

    private static final String SELECT_BASE =
            "SELECT u.*, r.nombre AS rol FROM usuarios u JOIN roles r ON u.id_rol = r.id_rol ";

    @Override
    public int insertar(Usuario u) throws DAOException {
        validarUsuario(u, false);
        validarContrasena(u.getContraseña());
        String sql = "INSERT INTO usuarios (id_usuario, nombre, correo, contrasena_hash, id_rol, activo) "
                   + "SELECT ?, ?, ?, ?, id_rol, ? FROM roles WHERE nombre = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, u.getId());
            ps.setString(2, u.getNombre().trim());
            ps.setString(3, u.getCorreo().trim());
            ps.setString(4, hash(u.getContraseña()));
            ps.setBoolean(5, u.isEstado());
            ps.setString(6, u.getRol().trim());
            if (ps.executeUpdate() == 0) {
                throw new DAOException("El rol '" + u.getRol() + "' no existe.");
            }
            return u.getId();
        } catch (SQLException e) {
            throw new DAOException("Error al registrar el usuario (¿identificación o correo repetido?): " + e.getMessage(), e);
        }
    }

    /** Actualiza los datos del usuario. La contraseña se cambia con cambiarContrasena(). */
    @Override
    public boolean actualizar(Usuario u) throws DAOException {
        validarUsuario(u, true);
        String sql = "UPDATE usuarios SET nombre = ?, correo = ?, id_rol = (SELECT id_rol FROM roles WHERE nombre = ?), "
                   + "activo = ? WHERE id_usuario = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, u.getNombre().trim());
            ps.setString(2, u.getCorreo().trim());
            ps.setString(3, u.getRol().trim());
            ps.setBoolean(4, u.isEstado());
            ps.setInt(5, u.getId());
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DAOException("Error al actualizar el usuario: " + e.getMessage(), e);
        }
    }

    public boolean cambiarContrasena(int idUsuario, String nuevaContrasena) throws DAOException {
        if (idUsuario <= 0) {
            throw new DAOException("El ID de usuario debe ser mayor a cero.");
        }
        validarContrasena(nuevaContrasena);
        String sql = "UPDATE usuarios SET contrasena_hash = ? WHERE id_usuario = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, hash(nuevaContrasena));
            ps.setInt(2, idUsuario);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DAOException("Error al cambiar la contraseña: " + e.getMessage(), e);
        }
    }

    /** Eliminación lógica: el usuario queda inactivo para no perder el historial. */
    @Override
    public boolean eliminar(int id) throws DAOException {
        if (id <= 0) {
            throw new DAOException("El ID de usuario debe ser mayor a cero.");
        }
        String sql = "UPDATE usuarios SET activo = 0 WHERE id_usuario = ?";
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DAOException("Error al desactivar el usuario: " + e.getMessage(), e);
        }
    }

    @Override
    public Usuario buscarPorId(int id) throws DAOException {
        if (id <= 0) {
            throw new DAOException("El ID de usuario debe ser mayor a cero.");
        }
        List<Usuario> r = consultar(SELECT_BASE + "WHERE u.id_usuario = ?", id);
        return r.isEmpty() ? null : r.get(0);
    }

    @Override
    public List<Usuario> listar() throws DAOException {
        return consultar(SELECT_BASE + "ORDER BY u.nombre");
    }

    public List<Usuario> listarPorRol(String rol) throws DAOException {
        if (rol == null || rol.isBlank()) {
            throw new DAOException("El rol es obligatorio para filtrar usuarios.");
        }
        return consultar(SELECT_BASE + "WHERE r.nombre = ? ORDER BY u.nombre", rol.trim());
    }

    /**
     * Login: devuelve el usuario si el correo y la contraseña son correctos
     * y está activo; si no, devuelve null.
     */
    public Usuario autenticar(String correo, String contrasena) throws DAOException {
        if (correo == null || correo.isBlank() || contrasena == null || contrasena.isEmpty()) {
            throw new DAOException("Debe ingresar correo y contraseña.");
        }
        List<Usuario> r = consultar(SELECT_BASE + "WHERE u.correo = ? AND u.contrasena_hash = ? AND u.activo = 1",
                correo.trim(), hash(contrasena));
        return r.isEmpty() ? null : r.get(0);
    }

    private void validarUsuario(Usuario u, boolean requiereId) throws DAOException {
        if (u == null) {
            throw new DAOException("El usuario no puede ser nulo.");
        }
        if (requiereId && u.getId() <= 0) {
            throw new DAOException("El ID del usuario debe ser mayor a cero.");
        }
        if (u.getNombre() == null || u.getNombre().isBlank()) {
            throw new DAOException("El nombre del usuario es obligatorio.");
        }
        if (u.getCorreo() == null || u.getCorreo().isBlank()) {
            throw new DAOException("El correo del usuario es obligatorio.");
        }
        if (u.getRol() == null || u.getRol().isBlank()) {
            throw new DAOException("El rol del usuario es obligatorio.");
        }
    }

    private void validarContrasena(String contrasena) throws DAOException {
        if (contrasena == null || contrasena.isBlank()) {
            throw new DAOException("La contraseña no puede estar vacía.");
        }
    }

    private List<Usuario> consultar(String sql, Object... params) throws DAOException {
        List<Usuario> lista = new ArrayList<>();
        try (Connection con = ConexionBD.getConexion();
             PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                ps.setObject(i + 1, params[i]);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new Usuario(rs.getInt("id_usuario"), rs.getString("nombre"), rs.getString("correo"),
                            rs.getString("contrasena_hash"), rs.getString("rol"), rs.getBoolean("activo")));
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new DAOException("Error al consultar usuarios: " + e.getMessage(), e);
        }
    }

    /** SHA-256 en hexadecimal (mismo resultado que HASHBYTES('SHA2_256', texto) en SQL Server). */
    static String hash(String texto) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(texto.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }
}
