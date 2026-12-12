package cl.thereyesrecords.disquera.service;

import java.util.List;
import java.math.BigDecimal;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import cl.thereyesrecords.disquera.model.Producto;
import cl.thereyesrecords.disquera.repository.ProductoRepository;

@Service
public class ProductoService {

    private final ProductoRepository productoRepository;

    public ProductoService(
            ProductoRepository productoRepository) {

        this.productoRepository = productoRepository;
    }

    public List<Producto> listar() {

        return productoRepository.findByActivoTrue();
    }

    public Producto buscarPorId(Long id) {

        return productoRepository.findById(id)

            .orElseThrow(() -> new ResponseStatusException(

                HttpStatus.NOT_FOUND,
                "Producto no encontrado"

            ));
    }

    public Producto guardar(Producto producto) {

        validarProducto(producto);

        producto.setId(null);
        producto.setActivo(true);
        producto.setFechaCreacion(null);

        return guardarProducto(producto);
    }

    public Producto actualizar(Long id, Producto datos) {

        Producto producto = buscarPorId(id);

        validarProducto(datos);

        producto.setCodigo(datos.getCodigo());
        producto.setNombre(datos.getNombre());
        producto.setDescripcion(datos.getDescripcion());
        producto.setCategoria(datos.getCategoria());
        producto.setPrecio(datos.getPrecio());
        producto.setDescuento(datos.getDescuento());
        producto.setStock(datos.getStock());
        producto.setStockCritico(datos.getStockCritico());
        producto.setImagen(datos.getImagen());

        return guardarProducto(producto);
    }

    public void desactivar(Long id) {

        Producto producto = buscarPorId(id);

        producto.setActivo(false);

        productoRepository.save(producto);
    }

    private Producto guardarProducto(Producto producto) {

        try {

            return productoRepository.saveAndFlush(producto);

        } catch (DataIntegrityViolationException error) {

            throw new ResponseStatusException(

                HttpStatus.CONFLICT,
                "El codigo ya existe o hay una restriccion de datos"

            );
        }
    }

    private void validarProducto(Producto producto) {

        // Validar codigo.

        if (producto.getCodigo() == null ||
                producto.getCodigo().trim().length() < 3 ||
                producto.getCodigo().trim().length() > 50) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "El codigo debe tener entre 3 y 50 caracteres"

            );
        }

        String codigo = producto.getCodigo()
                .trim()
                .toUpperCase(Locale.ROOT);

        // Validar nombre.

        if (producto.getNombre() == null ||
                producto.getNombre().isBlank() ||
                producto.getNombre().trim().length() > 100) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "El nombre es obligatorio y admite hasta 100 caracteres"

            );
        }

        // Validar descripcion opcional.

        if (producto.getDescripcion() != null &&
                producto.getDescripcion().length() > 500) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "La descripcion admite hasta 500 caracteres"

            );
        }

        // Validar categoria.

        if (producto.getCategoria() == null ||
                producto.getCategoria().isBlank()) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "Categoria obligatoria"

            );
        }

        String categoria = producto.getCategoria()

                .trim()
                .toLowerCase(Locale.ROOT);

        if (!List.of("microfono", "interfaz")
                .contains(categoria)) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "Categoria no valida"

            );
        }

        // Validar precio.

        if (producto.getPrecio() == null ||
                producto.getPrecio().signum() < 0 ||
                producto.getPrecio().scale() > 2 ||
                producto.getPrecio().compareTo(
                    new BigDecimal("2147483647.00")
                ) > 0) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "Precio invalido: debe ser no negativo y tener hasta dos decimales"

            );
        }

        // Validar stock.

        if (producto.getStock() == null ||
                producto.getStock() < 0) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "El stock debe ser mayor o igual a cero"

            );
        }

        // Validar stock critico opcional.

        if (producto.getStockCritico() != null &&
                producto.getStockCritico() < 0) {

            throw new ResponseStatusException(

                HttpStatus.BAD_REQUEST,
                "El stock critico no puede ser negativo"

            );
        }

        if (producto.getDescuento() == null) {

            producto.setDescuento(0);

        }

        if (producto.getDescuento() < 0 ||
                producto.getDescuento() > 99) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "El descuento debe estar entre 0 y 99"
            );

        }

        producto.setCodigo(codigo);

        producto.setNombre(
            producto.getNombre().trim()
        );

        producto.setCategoria(categoria);

        if (producto.getDescripcion() != null) {

            producto.setDescripcion(
                producto.getDescripcion().trim()
            );

        }
    }
}