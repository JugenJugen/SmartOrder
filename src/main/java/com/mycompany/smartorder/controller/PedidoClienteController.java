package com.mycompany.smartorder.controller;

import com.mycompany.smartorder.client.ClientConnector;
import com.mycompany.smartorder.client.Response;
import com.mycompany.smartorder.excepciones.ConexionException;
import com.mycompany.smartorder.model.Categoria;
import com.mycompany.smartorder.model.ItemPedido;
import com.mycompany.smartorder.model.Mesa;
import com.mycompany.smartorder.model.Producto;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 *
 * @author joshar
 */
public class PedidoClienteController {

    private final ClientConnector conexion;

    public PedidoClienteController(String host, int port, String tipo, int numero) throws ConexionException {
        this.conexion = new ClientConnector(host, port);
        try {
            this.conexion.conectarComoPunto(tipo, numero);
        } catch (ConexionException e) {
            this.conexion.close();
            throw e;
        }
    }

    public void setOnEvento(Consumer<Response> listener) {
        conexion.setOnEvento(listener);
    }

    public int enviarPedido(int mesa, String tipoPedido, String observacion, List<ItemPedido> items) throws ConexionException {
        var lista = new ArrayList<>();
        if (items != null) {
            for (ItemPedido it : items) {
                Map<String, Object> m = new HashMap<>();
                m.put("producto", it.getNombre());
                m.put("precio", it.getPrecioUnitario());
                m.put("cantidad", it.getCantidad());
                lista.add(m);
            }
        }

        Map<String, Object> p = new HashMap<>();
        p.put("mesa", mesa);
        p.put("tipoPedido", tipoPedido);
        p.put("observacion", observacion != null ? observacion : "");
        p.put("lista", lista);

        Response r = conexion.enviar("crearPedido", p);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        if (!(r.getData() instanceof Number num)) {
            throw new ConexionException("Respuesta inválida al crear pedido.");
        }
        return num.intValue();
    }

    public void cerrar() {
        conexion.close();
    }

public List listarPedidos() throws ConexionException {
        Response r = conexion.enviar("listarPedidos");
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        if (!(r.getData() instanceof List)) {
            return new ArrayList();
        }
        return (List) r.getData();
    }

    public void actualizarEstado(int pedidoId, String nuevoEstado) throws ConexionException {
        Map<String, Object> p = new HashMap<>();
        p.put("pedidoId", pedidoId);
        p.put("nuevoEstado", nuevoEstado);
        Response r = conexion.enviar("actualizarEstado", p);
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
    }

    public List<Mesa> obtenerMesas() throws ConexionException {
        Response r = conexion.enviar("obtenerMesas");
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        List<Mesa> mesas = new ArrayList<>();
        if (!(r.getData() instanceof List<?> raw)) {
            return mesas;
        }
        for (Object item : raw) {
            if (item instanceof Map<?, ?> m) {
                int numero = (m.get("numero") instanceof Number n) ? n.intValue() : 0;
                int capacidad = (m.get("capacidad") instanceof Number c) ? c.intValue() : 0;
                String estado = m.get("estado") != null ? String.valueOf(m.get("estado")) : "Disponible";
                mesas.add(new Mesa(numero, capacidad, estado));
            }
        }
        return mesas;
    }

    public List<Producto> obtenerProductosDisponibles() throws ConexionException {
        Response r = conexion.enviar("obtenerProductosDisponibles");
        if (!r.isSuccess()) {
            throw new ConexionException(r.getMessage());
        }
        List<Producto> productos = new ArrayList<>();
        if (!(r.getData() instanceof List<?> raw)) {
            return productos;
        }
        for (Object item : raw) {
            if (item instanceof Map<?, ?> m) {
                String nombre = m.get("nombre") != null ? String.valueOf(m.get("nombre")) : "";
                String descripcion = m.get("descripcion") != null ? String.valueOf(m.get("descripcion")) : "";
                double precio = (m.get("precio") instanceof Number pr) ? pr.doubleValue() : 0.0;
                boolean disponible = (m.get("disponible") instanceof Boolean b) ? b : true;
                int stock = (m.get("stock") instanceof Number st) ? st.intValue() : 0;
                String categoriaNombre = m.get("categoria") != null ? String.valueOf(m.get("categoria")) : "";

                Producto prod = new Producto(nombre, descripcion, precio, disponible, stock);
                if (!categoriaNombre.isBlank()) {
                    prod.setCategoria(new Categoria(categoriaNombre));
                }
                productos.add(prod);
            }
        }
        return productos;
    }
}
