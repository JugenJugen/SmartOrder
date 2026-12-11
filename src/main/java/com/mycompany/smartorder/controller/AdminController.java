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
import com.mycompany.smartorder.client.Response;
import com.mycompany.smartorder.excepciones.ConexionException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminController {

    private final ClientConnector conexion;

    public AdminController(String usuario, String contrasena) throws ConexionException {
        this("localhost", 5555, usuario, contrasena);
    }

    public AdminController(String host, int puerto, String usuario, String contrasena) throws ConexionException {
        if (usuario == null || contrasena == null) {
            throw new ConexionException("Debe iniciar sesión como administrador.");
        }
        this.conexion = new ClientConnector(host, puerto);
        Map<String, Object> payload = new HashMap<>();
        payload.put("usuario", usuario);
        payload.put("contrasena", contrasena);
        Response res = conexion.enviar("login", payload);
        if (!res.isSuccess()) {
            conexion.cerrar();
            throw new ConexionException(res.getMessage());
        }
        boolean esAdmin = res.getData() instanceof Map<?, ?> datos && "Administrador".equals(datos.get("rol"));
        if (!esAdmin) {
            conexion.cerrar();
            throw new ConexionException("Esta cuenta no tiene permiso de administrador.");
        }
    }

    public List listarProductosPorCategoria(String categoria) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("categoria", categoria);
        Response r = conexion.enviar("listarProductosCategoria", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        return (r.getData() instanceof List) ? (List) r.getData() : new ArrayList();
    }

    public void crearProducto(String nombre, String descripcion, double precio, int stock, String categoria) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("nombre", nombre);
        payload.put("descripcion", descripcion);
        payload.put("precio", precio);
        payload.put("stock", stock);
        payload.put("disponible", stock > 0);
        payload.put("categoria", categoria);
        Response r = conexion.enviar("crearProducto", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
    }

    public void actualizarProducto(int id, String nombre, String descripcion, double precio, int stock, String categoria) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", id);
        payload.put("nombre", nombre);
        payload.put("descripcion", descripcion);
        payload.put("precio", precio);
        payload.put("stock", stock);
        payload.put("disponible", stock > 0);
        payload.put("categoria", categoria);
        Response r = conexion.enviar("actualizarProducto", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
    }

    public boolean eliminarProducto(int id) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", id);
        Response r = conexion.enviar("eliminarProducto", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        return Boolean.TRUE.equals(r.getData());
    }

    public List listarUsuarios() throws ConexionException {
        Response r = conexion.enviar("listarUsuarios");
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        return (r.getData() instanceof List) ? (List) r.getData() : new ArrayList();
    }

    public void crearUsuario(int id, String nombre, String correo, String contrasena, String rol, boolean activo) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", id);
        payload.put("nombre", nombre);
        payload.put("correo", correo);
        payload.put("contrasena", contrasena);
        payload.put("rol", rol);
        payload.put("activo", activo);
        Response r = conexion.enviar("crearUsuario", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
    }

    public boolean eliminarUsuario(int id) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", id);
        Response r = conexion.enviar("eliminarUsuario", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        return Boolean.TRUE.equals(r.getData());
    }

    public List listarMesas() throws ConexionException {
        Response r = conexion.enviar("obtenerMesas");
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        return (r.getData() instanceof List) ? (List) r.getData() : new ArrayList();
    }

    public void crearMesa(int numero, int capacidad, String estado) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("numero", numero);
        payload.put("capacidad", capacidad);
        payload.put("estado", estado);
        Response r = conexion.enviar("crearMesa", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
    }

    public boolean eliminarMesa(int numero) throws ConexionException {
        Map<String, Object> payload = new HashMap<>();
        payload.put("numero", numero);
        Response r = conexion.enviar("eliminarMesa", payload);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        return Boolean.TRUE.equals(r.getData());
    }

    public void cerrar() {
        conexion.cerrar();
    }
}
