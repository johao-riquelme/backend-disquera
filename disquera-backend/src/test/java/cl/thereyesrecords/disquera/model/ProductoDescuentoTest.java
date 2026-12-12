package cl.thereyesrecords.disquera.model;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProductoDescuentoTest {

    private Producto crearProducto(String precio, int descuento) {

        Producto producto = new Producto();

        producto.setPrecio(new BigDecimal(precio));
        producto.setDescuento(descuento);

        return producto;
    }

    @Test
    void conservaPrecioSinDescuento() {

        Producto producto = crearProducto("15000.00", 0);

        assertEquals(
            new BigDecimal("15000.00"),
            producto.getPrecioFinal()
        );
    }

    @Test
    void aplicaDescuentoDelDiezPorCiento() {

        Producto producto = crearProducto("15000.00", 10);

        assertEquals(
            new BigDecimal("13500.00"),
            producto.getPrecioFinal()
        );
    }

    @Test
    void aplicaDescuentoDelCincuentaPorCiento() {

        Producto producto = crearProducto("15000.00", 50);

        assertEquals(
            new BigDecimal("7500.00"),
            producto.getPrecioFinal()
        );
    }

    @Test
    void conservaPrecisionDecimal() {

        Producto producto = crearProducto("15000.75", 10);

        assertEquals(
            new BigDecimal("13500.68"),
            producto.getPrecioFinal()
        );
    }

    @Test
    void aplicaDescuentoMaximo() {

        Producto producto = crearProducto("15000.00", 99);

        assertEquals(
            new BigDecimal("150.00"),
            producto.getPrecioFinal()
        );
    }
}