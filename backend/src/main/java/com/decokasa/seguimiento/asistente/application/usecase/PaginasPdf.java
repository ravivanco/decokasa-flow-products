package com.decokasa.seguimiento.asistente.application.usecase;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Número de páginas de un PDF real (ADR-0036), solo para comprobar que una cita apunta a una página posible. Sin
 * dependencias: cuenta los objetos {@code /Type /Page} visibles y, si no hay, el mayor {@code /Count} del árbol de
 * páginas. Un PDF con el árbol comprimido (flujos de objetos) no los muestra: entonces se acepta hasta
 * {@link #DESCONOCIDO} páginas, y la cita sigue siendo de un documento enviado en esa consulta.
 */
final class PaginasPdf {

    static final int DESCONOCIDO = 500;
    private static final Pattern PAGINA = Pattern.compile("/Type\\s*/Page(?![a-zA-Z])");
    private static final Pattern CUENTA = Pattern.compile("/Count\\s+(\\d{1,6})");

    private PaginasPdf() {
    }

    static int contar(byte[] contenido) {
        String texto = new String(contenido, StandardCharsets.ISO_8859_1);
        int paginas = 0;
        Matcher pagina = PAGINA.matcher(texto);
        while (pagina.find()) {
            paginas++;
        }
        if (paginas > 0) {
            return paginas;
        }
        int mayor = 0;
        Matcher cuenta = CUENTA.matcher(texto);
        while (cuenta.find()) {
            mayor = Math.max(mayor, Integer.parseInt(cuenta.group(1)));
        }
        return mayor > 0 ? mayor : DESCONOCIDO;
    }
}
