package com.mycompany.smartorder.server;

import com.mycompany.smartorder.client.Request;
import com.mycompany.smartorder.client.Response;
import com.mycompany.smartorder.dao.MesaDAO;
import com.mycompany.smartorder.dao.PedidoDAO;
import com.mycompany.smartorder.dao.ProductoDAO;
import com.mycompany.smartorder.dao.UsuarioDAO;
import com.mycompany.smartorder.excepciones.DAOException;
import com.mycompany.smartorder.model.Categoria;
import com.mycompany.smartorder.model.DetallePedido;
import com.mycompany.smartorder.model.ItemPedido;
import com.mycompany.smartorder.model.Mesa;
import com.mycompany.smartorder.model.Pedido;
import com.mycompany.smartorder.model.Producto;
import com.mycompany.smartorder.model.Usuario;
import java.io.*;
import java.net.Socket;
import java.util.*;
import java.util.logging.Level;
import java.util.logging.Logger;


public class ManejadorCliente implements Runnable {

    private static final Logger LOG = Logger.getLogger(ManejadorCliente.class.getName());
    private final Socket socket;
    private final PedidoDAO pedidos;
    private final MesaDAO mesas;
    private final ProductoDAO productos;
    private final UsuarioDAO usuarios;
    private final RegistroConexiones conexiones;
    private String tipoPunto;
    private int numeroPunto;
    private Integer idUsuario;
    private String rolSesion;
    private static final String ROL_ADMIN = "Administrador";
    private final Map<String, Response> confirmados = new LinkedHashMap<>();

    public ManejadorCliente(Socket socket, PedidoDAO pedidos, MesaDAO mesas) {
        this(socket, pedidos, mesas, new ProductoDAO(), new UsuarioDAO());
    }

    ManejadorCliente(Socket socket, PedidoDAO pedidos, MesaDAO mesas, RegistroConexiones conexiones) {
        this(socket, pedidos, mesas, new ProductoDAO(), new UsuarioDAO(), conexiones);
    }

    public ManejadorCliente(Socket socket, PedidoDAO pedidos, MesaDAO mesas, UsuarioDAO usuarios) {
        this(socket, pedidos, mesas, new ProductoDAO(), usuarios);
    }

    public ManejadorCliente(Socket socket, PedidoDAO pedidos, MesaDAO mesas, ProductoDAO productos, UsuarioDAO usuarios) {
        this(socket, pedidos, mesas, productos, usuarios, null);
    }

    private ManejadorCliente(Socket socket, PedidoDAO pedidos, MesaDAO mesas, ProductoDAO productos,
            UsuarioDAO usuarios, RegistroConexiones conexiones) {
        this.socket = socket;
        this.pedidos = pedidos;
        this.mesas = mesas;
        this.productos = productos;
        this.usuarios = usuarios;
        this.conexiones = conexiones;
    }

    @Override
    public void run() {
        try (Socket cliente = socket) {
            cliente.setSoTimeout(300000);
            try (ObjectInputStream in = new ObjectInputStream(cliente.getInputStream());
                 ObjectOutputStream out = new ObjectOutputStream(cliente.getOutputStream())) {
                out.flush();
                in.setObjectInputFilter(ObjectInputFilter.Config.createFilter(
                        "maxdepth=16;maxarray=10000;maxrefs=100000;maxbytes=8388608;"
                        + "com.mycompany.smartorder.client.Request;java.lang.String;"
                        + "java.lang.Integer;java.lang.Double;java.lang.Boolean;java.lang.Number;java.lang.Object;"
                        + "java.util.HashMap;java.util.LinkedHashMap;java.util.ArrayList;"
                        + "java.util.Map$Entry;!*"));
                while (true) {
                    Object objeto = in.readObject();
                    if (!(objeto instanceof Request)) {
                        break;
                    }
                    Request req = (Request) objeto;
                    Response respuesta = atender(req);
                    out.reset();
                    out.writeObject(respuesta);
                    out.flush();
                }
            }
        } catch (EOFException e) {
            // Desconexión normal
        } catch (IOException | ClassNotFoundException e) {
            LOG.log(Level.WARNING, "Conexión cerrada: " + identidad());
            Auditoria.advertencia("Servidor", "Conexión interrumpida (" + e.getClass().getSimpleName() + "): " + identidad());
        } finally {
            if (conexiones != null) {
                conexiones.eliminar(socket);
                System.out.println("Conexiones activas (aprox.): " + conexiones.cantidadActivas());
            }
            if (tipoPunto != null) {
                Auditoria.info("Servidor", "Desconectado: " + identidad());
            }
            System.out.println(Thread.currentThread().getName() + " - Desconectado: " + identidad());
        }
    }

    private Response atender(Request req) {
        String id = req.getRequestId();
        try {
            if (id == null || id.isBlank() || req.getAction() == null || req.getPayload() == null) {
                throw new IllegalArgumentException("Solicitud incompleta");
            }
            Map<String, Object> p = req.getPayload();
            switch (req.getAction()) {
                case "login":
                    return login(id, p);

                case "conectar":
                    if (tipoPunto != null) {
                        throw new IllegalArgumentException("Sesión ya identificada");
                    }
                    String tipo = texto(p.get("tipo")).toUpperCase(Locale.ROOT);
                    int numero = enteroPositivo(p.get("numero"));
                    if (!tipo.equals("MESA") && !tipo.equals("BARRA") && !tipo.equals("COCINA")
                            && !tipo.equals("SEGUIMIENTO")) {
                        throw new IllegalArgumentException("Tipo de punto inválido");
                    }
                    tipoPunto = tipo;
                    numeroPunto = numero;
                    if (conexiones != null) {
                        conexiones.identificar(socket, identidad());
                        System.out.println("Conexiones activas (aprox.): " + conexiones.cantidadActivas());
                    }
                    System.out.println(Thread.currentThread().getName() + " - Conectado: " + identidad());
                    Auditoria.info("Servidor", "Conectado: " + identidad());
                    return new Response(id, true, "Conectado como " + identidad(), null);

                case "obtenerMesas":
                    exigirConexion();
                    return obtenerMesas(id);

                case "obtenerProductosDisponibles":
                    exigirConexion();
                    return obtenerProductosDisponibles(id);

                case "crearPedido":
                    exigirConexion();
                    if (confirmados.containsKey(id)) {
                        return confirmados.get(id);
                    }
                    return crearPedido(id, p);

                case "listarPedidos":
                    exigirConexion();
                    return listarPedidos(id);

                case "actualizarEstado":
                    exigirConexion();
                    return actualizarEstado(id, p);

                case "listarProductosCategoria":
                    exigirConexion();
                    return listarProductosCategoria(id, p);

                case "crearProducto":
                    exigirRol(ROL_ADMIN);
                    return crearProducto(id, p);

                case "actualizarProducto":
                    exigirRol(ROL_ADMIN);
                    return actualizarProducto(id, p);

                case "eliminarProducto":
                    exigirRol(ROL_ADMIN);
                    return eliminarProducto(id, p);

                case "listarUsuarios":
                    exigirRol(ROL_ADMIN);
                    return listarUsuarios(id);

                case "crearUsuario":
                    exigirRol(ROL_ADMIN);
                    return crearUsuario(id, p);

                case "eliminarUsuario":
                    exigirRol(ROL_ADMIN);
                    return eliminarUsuario(id, p);

                case "crearMesa":
                    exigirRol(ROL_ADMIN);
                    return crearMesa(id, p);

                case "eliminarMesa":
                    exigirRol(ROL_ADMIN);
                    return eliminarMesa(id, p);

                default:
                    Auditoria.advertencia("Servidor", "Acción desconocida '" + req.getAction() + "' desde " + identidad());
                    return new Response(id, false, "Acción no permitida", null);
            }
        } catch (IllegalArgumentException e) {
            Auditoria.registrar(Auditoria.ADVERTENCIA, "Servidor",
                    req.getAction() + " rechazado (" + identidad() + "): " + e.getMessage(), idUsuario);
            return new Response(id, false, e.getMessage(), null);
        } catch (DAOException e) {
            LOG.log(Level.WARNING, "DAO: " + identidad(), e);
            Auditoria.registrar(Auditoria.ERROR, "Servidor",
                    req.getAction() + " falló (" + identidad() + "): " + e.getMessage(), idUsuario);
            return new Response(id, false, "No se pudo completar la operación. Revise el pedido y la conexión a BD.", null);
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Error inesperado", e);
            Auditoria.registrar(Auditoria.ERROR, "Servidor", "Error inesperado en " + req.getAction()
                    + " (" + identidad() + "): " + e, idUsuario);
            return new Response(id, false, "Error interno del servidor", null);
        }
    }

    private Response login(String id, Map<String, Object> p) throws DAOException {
        String usuarioInput = texto(p.get("usuario"));
        String contrasenaInput = texto(p.get("contrasena"));

        Usuario autenticado = usuarios.autenticar(usuarioInput, contrasenaInput);
        if (autenticado == null) {
            // Se registra el usuario intentado, nunca la contraseña.
            Auditoria.advertencia("Login", "Intento fallido para: " + usuarioInput);
            return new Response(id, false, "Credenciales incorrectas o usuario inactivo.", null);
        }
        idUsuario = autenticado.getId();
        rolSesion = autenticado.getRol();
        Auditoria.registrar(Auditoria.INFO, "Login", "Acceso concedido: " + autenticado.getNombre()
                + " (" + autenticado.getRol() + ")", idUsuario);

        Map<String, Object> datos = new HashMap<>();
        datos.put("id", autenticado.getId());
        datos.put("nombre", autenticado.getNombre());
        datos.put("correo", autenticado.getCorreo());
        datos.put("rol", autenticado.getRol());
        datos.put("activo", autenticado.isEstado());

        return new Response(id, true, "Acceso concedido", datos);
    }

    private Response obtenerMesas(String id) throws DAOException {
        List<Mesa> listaMesas = mesas.listar();
        var salida = new ArrayList<>();
        for (Mesa m : listaMesas) {
            Map<String, Object> fila = new HashMap<>();
            fila.put("numero", m.getNumeroMesa());
            fila.put("capacidad", m.getCapacidad());
            fila.put("estado", m.getEstado());
            salida.add(fila);
        }
        return new Response(id, true, "Mesas", salida);
    }

    private Response obtenerProductosDisponibles(String id) throws DAOException {
        List<Producto> listaProductos = productos.listarDisponibles();
        var salida = new ArrayList<>();
        for (Producto p : listaProductos) {
            Map<String, Object> fila = new HashMap<>();
            fila.put("nombre", p.getNombre());
            fila.put("descripcion", p.getDescripcion());
            fila.put("precio", p.getPrecio());
            fila.put("disponible", p.isDisponibilidad());
            fila.put("stock", p.getStock());
            fila.put("categoria", p.getCategoria() != null ? p.getCategoria().getNombre() : "");
            salida.add(fila);
        }
        return new Response(id, true, "Productos disponibles", salida);
    }

    private Response crearPedido(String id, Map<String, Object> p) throws DAOException {
        String tipo = texto(p.get("tipoPedido"));
        if (!(tipo.equalsIgnoreCase("Local") || tipo.equalsIgnoreCase("Llevar")
                || tipo.equalsIgnoreCase("Para llevar"))) {
            throw new IllegalArgumentException("Tipo de pedido inválido");
        }
        if (tipoPunto.equals("MESA") && p.get("mesa") != null
                && enteroPositivo(p.get("mesa")) != numeroPunto) {
            throw new IllegalArgumentException("La mesa no coincide con la sesión");
        }
        String obs = p.get("observacion") == null ? "" : textoOpcional(p.get("observacion"));
        Object datos = p.containsKey("lista") ? p.get("lista") : p.get("items");
        if (!(datos instanceof List<?>) || ((List<?>) datos).isEmpty()) {
            throw new IllegalArgumentException("Debe seleccionar productos");
        }
        List<ItemPedido> items = new ArrayList<>();
        Set<String> nombres = new HashSet<>();
        for (Object o : (List<?>) datos) {
            if (!(o instanceof Map<?, ?>)) {
                throw new IllegalArgumentException("Producto inválido");
            }
            Map<?, ?> m = (Map<?, ?>) o;
            String nombre = texto(m.get("producto"));
            int cantidad = enteroPositivo(m.get("cantidad"));
            if (!nombres.add(nombre.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Agrupe las cantidades del mismo producto");
            }
            items.add(new ItemPedido(nombre, 0.0, cantidad));
        }
        System.out.println(Thread.currentThread().getName() + " - Procesando: " + identidad());
        int nuevoId = pedidos.crearPedido(numeroPunto, tipoPunto, tipo, obs, items, null);
        Response respuesta = new Response(id, true, "Pedido creado", nuevoId);
        if (confirmados.size() >= 256) {
            confirmados.remove(confirmados.keySet().iterator().next());
        }
        confirmados.put(id, respuesta);
        System.out.println(Thread.currentThread().getName() + " - Pedido #" + nuevoId + " confirmado: " + identidad());
        Auditoria.info("Pedidos", "Pedido #" + nuevoId + " recibido desde " + identidad()
                + " (" + items.size() + " productos)");
        return respuesta;
    }

    private Response listarPedidos(String id) throws DAOException {
        List<Pedido> lista = pedidos.listarTodos();
        var resultado = new ArrayList<>();
        for (Pedido ped : lista) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", ped.getId());
            m.put("mesa", ped.getMesa() != null ? ped.getMesa().getNumeroMesa() : 0);
            m.put("tipoPedido", ped.getTipoPedido());
            m.put("estado", ped.getEstado());
            m.put("total", ped.getTotal());

            var detalles = new ArrayList<>();
            for (DetallePedido d : ped.getDetalles()) {
                Map<String, Object> dm = new HashMap<>();
                dm.put("producto", d.getProducto() != null ? d.getProducto().getNombre() : "Producto");
                dm.put("cantidad", d.getCantidad());
                dm.put("precio", d.getPrecioUnitario());
                dm.put("observacion", d.getObservacion());
                detalles.add(dm);
            }
            m.put("items", detalles);
            resultado.add(m);
        }
        return new Response(id, true, "Pedidos", resultado);
    }

    private Response actualizarEstado(String id, Map<String, Object> p) throws DAOException {
        int pedidoId = enteroPositivo(p.get("pedidoId"));
        String nuevoEstado = texto(p.get("nuevoEstado"));
        boolean ok = pedidos.actualizarEstado(pedidoId, nuevoEstado, null);
        if (!ok) {
            return new Response(id, false, "No se encontró el pedido #" + pedidoId, null);
        }
        Auditoria.registrar(Auditoria.INFO, "Cocina", "Pedido #" + pedidoId + " -> " + nuevoEstado
                + " (" + identidad() + ")", idUsuario);
        return new Response(id, true, "Estado actualizado", null);
    }

    private Response listarProductosCategoria(String id, Map<String, Object> p) throws DAOException {
        String categoria = texto(p.get("categoria"));
        List<Producto> lista = productos.listarPorCategoria(categoria);
        var salida = new ArrayList<>();
        for (Producto prod : lista) {
            Map<String, Object> fila = new HashMap<>();
            fila.put("id", prod.getId());
            fila.put("nombre", prod.getNombre());
            fila.put("descripcion", prod.getDescripcion());
            fila.put("precio", prod.getPrecio());
            fila.put("stock", prod.getStock());
            fila.put("disponible", prod.isDisponibilidad());
            fila.put("categoria", prod.getCategoria() != null ? prod.getCategoria().getNombre() : categoria);
            salida.add(fila);
        }
        return new Response(id, true, "Productos por categoría", salida);
    }

    private Response crearProducto(String id, Map<String, Object> p) throws DAOException {
        String nombre = texto(p.get("nombre"));
        String descripcion = p.get("descripcion") == null ? "" : textoOpcional(p.get("descripcion"));
        double precio = (p.get("precio") instanceof Number) ? ((Number) p.get("precio")).doubleValue() : 0.0;
        int stock = (p.get("stock") instanceof Number) ? ((Number) p.get("stock")).intValue() : 0;
        boolean disponible = (p.get("disponible") instanceof Boolean) ? (Boolean) p.get("disponible") : stock > 0;
        String categoria = texto(p.get("categoria"));

        Producto prod = new Producto(nombre, descripcion, precio, disponible, stock);
        prod.setCategoria(new Categoria(categoria));
        productos.insertar(prod);
        Auditoria.registrar(Auditoria.INFO, "Administracion", "Producto creado: " + nombre, idUsuario);
        return new Response(id, true, "Producto creado", null);
    }

    private Response actualizarProducto(String id, Map<String, Object> p) throws DAOException {
        int prodId = enteroPositivo(p.get("id"));
        String nombre = texto(p.get("nombre"));
        String descripcion = p.get("descripcion") == null ? "" : textoOpcional(p.get("descripcion"));
        double precio = (p.get("precio") instanceof Number) ? ((Number) p.get("precio")).doubleValue() : 0.0;
        int stock = (p.get("stock") instanceof Number) ? ((Number) p.get("stock")).intValue() : 0;
        boolean disponible = (p.get("disponible") instanceof Boolean) ? (Boolean) p.get("disponible") : stock > 0;
        String categoria = texto(p.get("categoria"));

        Producto prod = new Producto(nombre, descripcion, precio, disponible, stock);
        prod.setId(prodId);
        prod.setCategoria(new Categoria(categoria));
        productos.actualizar(prod);
        Auditoria.registrar(Auditoria.INFO, "Administracion", "Producto #" + prodId + " actualizado", idUsuario);
        return new Response(id, true, "Producto actualizado", null);
    }

    private Response eliminarProducto(String id, Map<String, Object> p) throws DAOException {
        int prodId = enteroPositivo(p.get("id"));
        boolean ok = productos.eliminar(prodId);
        Auditoria.registrar(Auditoria.INFO, "Administracion", "Producto #" + prodId + " eliminado" + (ok ? "" : " (no existía)"), idUsuario);
        return new Response(id, true, "Producto eliminado", ok);
    }

    private Response listarUsuarios(String id) throws DAOException {
        List<Usuario> lista = usuarios.listar();
        var salida = new ArrayList<>();
        for (Usuario u : lista) {
            Map<String, Object> fila = new HashMap<>();
            fila.put("id", u.getId());
            fila.put("nombre", u.getNombre());
            fila.put("correo", u.getCorreo());
            fila.put("rol", u.getRol());
            fila.put("activo", u.isEstado());
            salida.add(fila);
        }
        return new Response(id, true, "Usuarios", salida);
    }

    private Response crearUsuario(String id, Map<String, Object> p) throws DAOException {
        int usrId = enteroPositivo(p.get("id"));
        String nombre = texto(p.get("nombre"));
        String correo = texto(p.get("correo"));
        String contrasena = texto(p.get("contrasena"));
        String rol = texto(p.get("rol"));
        boolean activo = (p.get("activo") instanceof Boolean) ? (Boolean) p.get("activo") : true;

        Usuario nuevo = new Usuario(usrId, nombre, correo, contrasena, rol, activo);
        usuarios.insertar(nuevo);
        Auditoria.registrar(Auditoria.INFO, "Administracion", "Usuario registrado: " + correo + " (" + rol + ")", idUsuario);
        return new Response(id, true, "Usuario registrado", null);
    }

    private Response eliminarUsuario(String id, Map<String, Object> p) throws DAOException {
        int usrId = enteroPositivo(p.get("id"));
        boolean ok = usuarios.eliminar(usrId);
        Auditoria.registrar(Auditoria.INFO, "Administracion", "Usuario #" + usrId + " desactivado/eliminado" + (ok ? "" : " (no existía)"), idUsuario);
        return new Response(id, true, "Usuario actualizado", ok);
    }

    private Response crearMesa(String id, Map<String, Object> p) throws DAOException {
        int numero = enteroPositivo(p.get("numero"));
        int capacidad = enteroPositivo(p.get("capacidad"));
        String estado = p.get("estado") == null ? "Disponible" : texto(p.get("estado"));

        Mesa m = new Mesa(numero, capacidad, estado);
        mesas.insertar(m);
        Auditoria.registrar(Auditoria.INFO, "Administracion", "Mesa " + numero + " registrada", idUsuario);
        return new Response(id, true, "Mesa registrada", null);
    }

    private Response eliminarMesa(String id, Map<String, Object> p) throws DAOException {
        int numero = enteroPositivo(p.get("numero"));
        boolean ok = mesas.eliminar(numero);
        Auditoria.registrar(Auditoria.INFO, "Administracion", "Mesa " + numero + " eliminada" + (ok ? "" : " (no existía)"), idUsuario);
        return new Response(id, true, "Mesa eliminada", ok);
    }

    /** Solo permite la acción si la sesión inició con login y tiene el rol indicado. */
    private void exigirRol(String rolRequerido) {
        if (rolSesion == null) {
            throw new IllegalArgumentException("Inicie sesión primero");
        }
        if (!rolRequerido.equals(rolSesion)) {
            Auditoria.advertencia("Seguridad", "Acceso denegado a sesión con rol " + rolSesion + " (" + identidad() + ")");
            throw new IllegalArgumentException("No tiene permiso para esta acción");
        }
    }

    /** Acepta una sesión identificada como punto (mesa, barra, cocina) o una sesión con login válido. */
    private void exigirConexion() {
        if (tipoPunto == null && rolSesion == null) {
            throw new IllegalArgumentException("Identifique el punto o inicie sesión primero");
        }
    }

    private String identidad() {
        return tipoPunto == null ? "sin identificar" : tipoPunto + " " + numeroPunto;
    }

    private static int enteroPositivo(Object o) {
        if (!(o instanceof Integer) || (Integer) o <= 0) {
            throw new IllegalArgumentException("Se requiere un entero positivo");
        }
        return (Integer) o;
    }

    private static String texto(Object o) {
        String s = textoOpcional(o);
        if (s.isBlank()) {
            throw new IllegalArgumentException("Texto obligatorio");
        }
        return s;
    }

    private static String textoOpcional(Object o) {
        if (!(o instanceof String)) {
            throw new IllegalArgumentException("Texto inválido");
        }
        return ((String) o).trim();
    }
}
