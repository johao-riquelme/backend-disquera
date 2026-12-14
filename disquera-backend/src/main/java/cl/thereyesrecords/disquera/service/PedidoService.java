package cl.thereyesrecords.disquera.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import cl.thereyesrecords.disquera.dto.PedidoRequest;

import cl.thereyesrecords.disquera.model.Pedido;
import cl.thereyesrecords.disquera.model.DetallePedido;
import cl.thereyesrecords.disquera.model.DetallePlanPedido;
import cl.thereyesrecords.disquera.model.Producto;
import cl.thereyesrecords.disquera.model.Plan;
import cl.thereyesrecords.disquera.model.Usuario;

import cl.thereyesrecords.disquera.repository.PedidoRepository;
import cl.thereyesrecords.disquera.repository.DetallePedidoRepository;
import cl.thereyesrecords.disquera.repository.DetallePlanPedidoRepository;
import cl.thereyesrecords.disquera.repository.PlanRepository;
import cl.thereyesrecords.disquera.repository.UsuarioRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import java.util.Objects;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class PedidoService {

    private final PedidoRepository pedidoRepository;
    private final DetallePedidoRepository detallePedidoRepository;
    private final DetallePlanPedidoRepository detallePlanPedidoRepository;
    private final PlanRepository planRepository;
    private final UsuarioRepository usuarioRepository;
    private final EntityManager entityManager;

    private record ClaveItem(String tipo, Long id) {
    }

    public PedidoService(
            PedidoRepository pedidoRepository,
            DetallePedidoRepository detallePedidoRepository,
            DetallePlanPedidoRepository detallePlanPedidoRepository,
            PlanRepository planRepository,
            UsuarioRepository usuarioRepository,
            EntityManager entityManager) {

        this.pedidoRepository = pedidoRepository;
        this.detallePedidoRepository = detallePedidoRepository;
        this.detallePlanPedidoRepository = detallePlanPedidoRepository;
        this.planRepository = planRepository;
        this.usuarioRepository = usuarioRepository;
        this.entityManager = entityManager;
    }

    private Long obtenerIdUsuarioAutenticado() {

        Authentication autenticacion =
                SecurityContextHolder
                        .getContext()
                        .getAuthentication();

        if (autenticacion == null
                || !autenticacion.isAuthenticated()
                || "anonymousUser".equals(
                        autenticacion.getPrincipal())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Debes iniciar sesion para realizar un pedido");
        }

        String correo = autenticacion.getName();

        Usuario usuario = usuarioRepository
                .findByCorreoIgnoreCase(correo)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "La sesion del usuario no es valida"
                        )
                );

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "El usuario se encuentra desactivado"
            );
        }

        return usuario.getId();
    }

    private String obtenerTipo(PedidoRequest.Item item) {

        if (item.tipo() == null) {
            return "producto";
        }

        String tipo = item.tipo()
                .trim()
                .toLowerCase(Locale.ROOT);

        if (!tipo.equals("producto")
                && !tipo.equals("plan")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipo de articulo no valido"
            );
        }

        return tipo;
    }

    @Transactional
    public Pedido crearPedido(PedidoRequest solicitud) {
        if (solicitud != null && solicitud.cliente() != null
                && "webpay".equalsIgnoreCase(solicitud.cliente().metodoPago())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Para Webpay utiliza /api/v1/webpay/iniciar");
        }
        return crearPedidoInterno(solicitud, false);
    }

    @Transactional
    public Pedido crearPedidoWebpay(PedidoRequest solicitud) {
        return crearPedidoInterno(solicitud, true);
    }

    private Pedido crearPedidoInterno(PedidoRequest solicitud, boolean webpay) {

        if (solicitud == null
                || solicitud.cliente() == null
                || solicitud.items() == null
                || solicitud.items().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El pedido debe incluir cliente y articulos"
            );
        }

        PedidoRequest.Cliente cliente = solicitud.cliente();

        String metodoEntrega = cliente.metodoEntrega() == null
                ? "domicilio"
                : cliente.metodoEntrega();

        if (!"domicilio".equals(metodoEntrega)
                && !"retiro".equals(metodoEntrega)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Metodo de entrega no valido"
            );
        }

        boolean domicilio = "domicilio".equals(metodoEntrega);
        if (cliente.telefono() == null
                || !cliente.telefono().matches("^\\+?[0-9]{8,15}$")) {

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Debes ingresar un número de teléfono válido"
        );
        }
        if (cliente.nombre() == null
                || cliente.nombre().isBlank()
                || cliente.apellido() == null
                || cliente.apellido().isBlank()
                || cliente.email() == null
                || cliente.email().isBlank()
                || (domicilio && (
                    cliente.direccion() == null
                    || cliente.direccion().isBlank()
                    || cliente.comuna() == null
                    || cliente.comuna().isBlank()
                    || cliente.region() == null
                    || cliente.region().isBlank()
                ))) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Faltan datos obligatorios del cliente"
            );
        }

        Long usuarioId = obtenerIdUsuarioAutenticado();
        Map<ClaveItem, Integer> cantidades =
                new LinkedHashMap<>();

        try {

            for (PedidoRequest.Item item : solicitud.items()) {

                if (item == null
                        || item.id() == null
                        || item.id() <= 0
                        || item.cantidad() == null
                        || item.cantidad() <= 0) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Los articulos deben tener ID y cantidad validos"
                    );
                }

                String tipo = obtenerTipo(item);

                ClaveItem clave = new ClaveItem(
                        tipo,
                        item.id()
                );

                cantidades.merge(
                        clave,
                        item.cantidad(),
                        Math::addExact
                );
            }

        } catch (ArithmeticException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La cantidad solicitada es demasiado grande"
            );
        }

        List<ClaveItem> clavesProductos =
                cantidades.keySet()
                        .stream()
                        .filter(clave ->
                                clave.tipo().equals("producto"))
                        .sorted(Comparator.comparing(ClaveItem::id))
                        .toList();

        List<ClaveItem> clavesPlanes =
                cantidades.keySet()
                        .stream()
                        .filter(clave ->
                                clave.tipo().equals("plan"))
                        .sorted(Comparator.comparing(ClaveItem::id))
                        .toList();

        Map<ClaveItem, Producto> productos =
                new LinkedHashMap<>();

        Map<ClaveItem, Plan> planes =
                new LinkedHashMap<>();

        Map<ClaveItem, BigDecimal> subtotales =
                new LinkedHashMap<>();

        BigDecimal totalExacto = BigDecimal.ZERO;
        long total;

        try {

            for (ClaveItem clave : clavesProductos) {

                Producto producto = entityManager.find(
                        Producto.class,
                        clave.id(),
                        LockModeType.PESSIMISTIC_WRITE
                );

                if (producto == null
                        || !Boolean.TRUE.equals(
                                producto.getActivo())) {

                    throw new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Producto no encontrado: " + clave.id()
                    );
                }

                int cantidad = cantidades.get(clave);

                int stockDisponible =
                        producto.getStock() == null
                                ? 0
                                : producto.getStock();

                if (stockDisponible < cantidad) {

                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Stock insuficiente para: "
                                    + producto.getNombre()
                    );
                }

                if (producto.getPrecio() == null
                        || producto.getPrecio().signum() < 0) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Precio invalido para: "
                                    + producto.getNombre()
                    );
                }
                BigDecimal subtotal = producto.getPrecioFinal()
                        .multiply(BigDecimal.valueOf(cantidad));

                totalExacto = totalExacto.add(subtotal);

                productos.put(clave, producto);
                subtotales.put(clave, subtotal);
            }

            for (ClaveItem clave : clavesPlanes) {

                Plan plan = planRepository
                        .findById(clave.id())
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Plan no encontrado: " + clave.id()
                                )
                        );

                if (!Boolean.TRUE.equals(plan.getActivo())) {

                    throw new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "El plan no esta disponible: "
                                    + clave.id()
                    );
                }
                if (plan.getPrecio() == null
                        || plan.getPrecio() <= 0) {

                    throw new ResponseStatusException(
                            HttpStatus.BAD_REQUEST,
                            "Precio invalido para: "
                                    + plan.getNombre()
                    );
                }
                int cantidad = cantidades.get(clave);

                long subtotal = Math.multiplyExact(
                        plan.getPrecio().longValue(),
                        (long) cantidad
                );

                totalExacto = totalExacto.add(
                        BigDecimal.valueOf(subtotal)
                );

                planes.put(clave, plan);

                subtotales.put(
                        clave,
                        BigDecimal.valueOf(subtotal)
                );
            }

            // Redondear una sola vez al peso chileno.
            total = totalExacto
                    .setScale(0, RoundingMode.HALF_UP)
                    .longValueExact();

        } catch (ArithmeticException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El total del pedido excede el limite permitido"
            );
        }

        String nombreCompleto =
                cliente.nombre().trim()
                        + " "
                        + cliente.apellido().trim();
        String correo = cliente.email()
                .trim()
                .toLowerCase(Locale.ROOT);
        if (nombreCompleto.length() > 150
                || correo.length() > 255) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Nombre o correo demasiado largo"
            );
        }
        String direccionCompleta = domicilio

                ? cliente.direccion().trim()
                    + ", "
                    + cliente.comuna().trim()
                    + ", "
                    + cliente.region().trim()

                : "Retiro en tienda";

        if (direccionCompleta.length() > 255) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "La direccion completa es demasiado larga"
            );
        }

        Pedido pedido = new Pedido();

        pedido.setUsuarioId(usuarioId);
        pedido.setNombreCliente(nombreCompleto);
        pedido.setCorreoCliente(correo);
        pedido.setDireccionEnvio(direccionCompleta);
        pedido.setMetodoEntrega(metodoEntrega);
        pedido.setTelefono(cliente.telefono().trim());
        if (webpay && (
                solicitud.total() == null ||
                solicitud.total().longValue() != total
        )) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "El monto del carrito cambio. Actualiza los productos antes de pagar."
            );

        }

        pedido.setTotal(total);

        if (webpay && total <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El monto de Webpay debe ser mayor a cero");
        }
        String medioPago = webpay ? "webpay" : "simulado";

        pedido.setMedioPago(medioPago);
        pedido.setEstado(medioPago.equals("webpay") ? "pendiente_pago" : "aprobado_simulado");

        Pedido pedidoGuardado =
                pedidoRepository.save(pedido);

        List<DetallePedido> detallesProductos =
                new ArrayList<>();

        for (Map.Entry<ClaveItem, Producto> entrada
                : productos.entrySet()) {
            ClaveItem clave = entrada.getKey();
            Producto producto = entrada.getValue();
            int cantidad = cantidades.get(clave);
            DetallePedido detalle = new DetallePedido();
            detalle.setPedidoId(pedidoGuardado.getId());
            detalle.setProductoId(clave.id());
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(producto.getPrecioFinal());
            detalle.setSubtotal(subtotales.get(clave));
            detallesProductos.add(detalle);
            producto.setStock(
                    producto.getStock() - cantidad
            );
        }
        if (!detallesProductos.isEmpty()) {
            detallePedidoRepository.saveAll(detallesProductos);
        }

        List<DetallePlanPedido> detallesPlanes =
                new ArrayList<>();
        for (Map.Entry<ClaveItem, Plan> entrada
                : planes.entrySet()) {
            ClaveItem clave = entrada.getKey();
            Plan plan = entrada.getValue();
            int cantidad = cantidades.get(clave);
            DetallePlanPedido detalle = new DetallePlanPedido();
            detalle.setPedidoId(pedidoGuardado.getId());
            detalle.setPlanId(clave.id());
            detalle.setCantidad(cantidad);
            detalle.setPrecioUnitario(plan.getPrecio());

            detalle.setSubtotal(
                    subtotales.get(clave).longValueExact()
            );

            detallesPlanes.add(detalle);
        }
        if (!detallesPlanes.isEmpty()) {
            detallePlanPedidoRepository.saveAll(detallesPlanes);
        }
        return pedidoGuardado;
    }

    // La confirmacion conserva el bloqueo hasta terminar su transaccion.
    @Transactional(propagation = Propagation.MANDATORY)
    public Pedido buscarPedidoWebpayBloqueado(String tokenWs) {
        Long usuarioId = obtenerIdUsuarioAutenticado();
        Pedido pedido = entityManager.createQuery(
                "select p from Pedido p where p.tokenWs = :token", Pedido.class)
                .setParameter("token", tokenWs)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList().stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Pedido no encontrado"));
        if (!Objects.equals(usuarioId, pedido.getUsuarioId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "El pedido no pertenece al usuario autenticado");
        }
        if (!"webpay".equalsIgnoreCase(pedido.getMedioPago())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El pedido no corresponde a Webpay");
        }
        return pedido;
    }

    // El estado y la devolucion de inventario se guardan atomicamente.
    @Transactional
    public void finalizarWebpayFallido(Long pedidoId, String estado) {
        if (!List.of("error_webpay", "anulado_webpay", "rechazado_webpay").contains(estado)) {
            throw new IllegalArgumentException("Estado de fallo invalido");
        }
        Pedido pedido = entityManager.find(Pedido.class, pedidoId,
                LockModeType.PESSIMISTIC_WRITE);
        if (pedido == null || !"pendiente_pago".equals(pedido.getEstado())) {
            return;
        }
        pedido.setEstado(estado);
        revertirStockPedido(pedidoId);
    }

    @Transactional
    public void revertirStockPedido(Long pedidoId) {
        List<DetallePedido> detalles = new ArrayList<>(detallePedidoRepository.findByPedidoId(pedidoId));
        detalles.sort(Comparator.comparing(DetallePedido::getProductoId));
        for (DetallePedido detalle : detalles) {
            Producto producto = entityManager.find(
                    Producto.class,
                    detalle.getProductoId(),
                    LockModeType.PESSIMISTIC_WRITE
            );
            if (producto != null) {
                int stockActual = producto.getStock() == null ? 0 : producto.getStock();
                producto.setStock(stockActual + detalle.getCantidad());
            }
        }
    }
}