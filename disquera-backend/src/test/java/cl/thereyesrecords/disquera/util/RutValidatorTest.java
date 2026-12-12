package cl.thereyesrecords.disquera.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RutValidatorTest {

    @Test
    void aceptaRunValido() {
        assertTrue(RutValidator.esValido("123456785"));
    }

    @Test
    void rechazaDigitoVerificadorIncorrecto() {
        assertFalse(RutValidator.esValido("123456789"));
    }

    @Test
    void aceptaDigitoVerificadorK() {
        assertTrue(RutValidator.esValido("1000005K"));
    }

    @Test
    void aceptaKMinuscula() {
        assertTrue(RutValidator.esValido("1000005k"));
    }

    @Test
    void aceptaDigitoVerificadorCero() {
        assertTrue(RutValidator.esValido("1234560"));
    }

    @Test
    void rechazaRunConPuntos() {
        assertFalse(RutValidator.esValido("12.345.6785"));
    }

    @Test
    void rechazaRunConGuion() {
        assertFalse(RutValidator.esValido("12345678-5"));
    }

    @Test
    void rechazaRunDemasiadoCorto() {
        assertFalse(RutValidator.esValido("12345"));
    }

    @Test
    void rechazaRunDemasiadoLargo() {
        assertFalse(RutValidator.esValido("12345678901"));
    }

    @Test
    void rechazaRunNulo() {
        assertFalse(RutValidator.esValido(null));
    }

    @Test
    void rechazaRunVacio() {
        assertFalse(RutValidator.esValido(""));
    }

    @Test
    void rechazaCaracteresInvalidos() {
        assertFalse(RutValidator.esValido("ABCDEFGHK"));
    }

    @Test
    void rechazaCerosIniciales() {
        assertFalse(RutValidator.esValido("01234560"));
    }
}
