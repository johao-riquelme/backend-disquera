package cl.thereyesrecords.disquera.util;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

public final class ZonaRegistroValidator {

    private static final Set<String> ZONAS = cargarZonas();

    private ZonaRegistroValidator() {}

    private static Set<String> cargarZonas() {

        InputStream archivo = ZonaRegistroValidator.class
                .getResourceAsStream("/zonas-registro.tsv");

        if (archivo == null) {
            throw new IllegalStateException(
                "No se encontro el archivo de regiones y comunas"
            );
        }

        try (
            BufferedReader lector = new BufferedReader(
                new InputStreamReader(
                    archivo,
                    StandardCharsets.UTF_8
                )
            )
        ) {

            return lector.lines()
                    .collect(Collectors.toUnmodifiableSet());

        } catch (IOException ex) {

            throw new IllegalStateException(
                "No se pudieron cargar las zonas",
                ex
            );
        }
    }

    public static boolean esValida(
            String region,
            String comuna) {

        if (region == null || comuna == null) {
            return false;
        }

        return ZONAS.contains(
            region.trim() + "\t" + comuna.trim()
        );
    }
}