
package cl.thereyesrecords.disquera.util;

import java.util.Locale;

public final class RutValidator {

    private RutValidator() {
    }

    // Normalizar el RUN.

    public static String normalizar(String run) {

        if (run == null) {
            return null;
        }

        return run.trim().toUpperCase(Locale.ROOT);

    }

    // Validar el RUN mediante el algoritmo módulo 11.

    public static boolean esValido(String run) {

        String valor = normalizar(run);

        if (valor == null) {
            return false;
        }

        // Entre 7 y 9 caracteres.
        // Sin puntos, guiones ni ceros iniciales.

        if (!valor.matches("^[1-9][0-9]{5,7}[0-9K]$")) {
            return false;
        }

        String cuerpo = valor.substring(
            0,
            valor.length() - 1
        );

        char digitoIngresado = valor.charAt(
            valor.length() - 1
        );

        int suma = 0;
        int multiplicador = 2;

        for (int i = cuerpo.length() - 1; i >= 0; i--) {

            int digito = Character.getNumericValue(
                cuerpo.charAt(i)
            );

            suma += digito * multiplicador;

            multiplicador++;

            if (multiplicador > 7) {
                multiplicador = 2;
            }

        }

        int resultado = 11 - (suma % 11);

        char digitoCalculado;

        if (resultado == 11) {

            digitoCalculado = '0';

        } else if (resultado == 10) {

            digitoCalculado = 'K';

        } else {

            digitoCalculado = Character.forDigit(
                resultado,
                10
            );

        }

        return digitoCalculado == digitoIngresado;

    }

}
