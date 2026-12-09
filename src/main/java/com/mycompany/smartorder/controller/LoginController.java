/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.mycompany.smartorder.controller;

/**
 *
 * @author angel
 */
import com.mycompany.smartorder.client.ClientConnector;
import com.mycompany.smartorder.client.Request;
import com.mycompany.smartorder.client.Response;
import com.mycompany.smartorder.excepciones.ConexionException;
import com.mycompany.smartorder.model.Usuario;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class LoginController {

    private final String host;
    private final int puerto;

    public LoginController() {
        this("127.0.0.1", 5555);
    }

    public LoginController(String host, int puerto) {
        this.host = host;
        this.puerto = puerto;
    }

    public ResultadoLogin autenticar(String correoOrUsuario, String contrasena) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("usuario", correoOrUsuario);
        payload.put("contrasena", contrasena);

        Request req = new Request(UUID.randomUUID().toString(), "login", payload);

        try (ClientConnector connector = new ClientConnector(host, puerto)) {
            Response resp = connector.enviar(req);
            if (resp == null) {
                return ResultadoLogin.error("No se recibió respuesta del servidor.");
            }
            if (!resp.isSuccess() || !(resp.getData() instanceof Map<?, ?> datos)) {
                return ResultadoLogin.error(resp.getMessage() != null
                        ? resp.getMessage()
                        : "Credenciales incorrectas o usuario inactivo.");
            }

            Usuario usuario = mapearUsuario(datos);
            if (usuario == null) {
                return ResultadoLogin.error("Respuesta de autenticación incompleta.");
            }
            return ResultadoLogin.exito(usuario, resp.getMessage());
        }
    }

    private Usuario mapearUsuario(Map<?, ?> datos) {
        Object idObj = datos.get("id");
        Object nombreObj = datos.get("nombre");
        Object correoObj = datos.get("correo");
        Object rolObj = datos.get("rol");
        Object activoObj = datos.get("activo");

        if (nombreObj == null || rolObj == null) {
            return null;
        }

        int id = (idObj instanceof Number num) ? num.intValue() : 0;
        String nombre = String.valueOf(nombreObj);
        String correo = (correoObj != null) ? String.valueOf(correoObj) : "";
        String rol = String.valueOf(rolObj);
        boolean activo = (activoObj instanceof Boolean b) ? b : true;

        return new Usuario(id, nombre, correo, "", rol, activo);
    }

    public static class ResultadoLogin {

        private final boolean ok;
        private final Usuario usuario;
        private final String mensaje;

        private ResultadoLogin(boolean ok, Usuario usuario, String mensaje) {
            this.ok = ok;
            this.usuario = usuario;
            this.mensaje = mensaje;
        }

        public static ResultadoLogin exito(Usuario usuario, String mensaje) {
            return new ResultadoLogin(true, usuario, mensaje);
        }

        public static ResultadoLogin error(String mensaje) {
            return new ResultadoLogin(false, null, mensaje);
        }

        public boolean isOk() {
            return ok;
        }

        public Usuario getUsuario() {
            return usuario;
        }

        public String getMensaje() {
            return mensaje;
        }
    }
}
