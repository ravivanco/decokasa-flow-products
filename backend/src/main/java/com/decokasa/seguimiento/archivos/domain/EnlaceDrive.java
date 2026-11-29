package com.decokasa.seguimiento.archivos.domain;

import java.net.URI;
import java.util.Set;

/**
 * Enlace que Google Drive devuelve para un archivo (webViewLink). Para un PDF o una imagen es
 * {@code https://drive.google.com/file/d/…}; para Excel u otros archivos de Office, Drive los abre con sus editores y
 * devuelve {@code https://docs.google.com/spreadsheets/d/…} (comprobado en producción el 2026-11-29). Los dos son de
 * Google y se aceptan; cualquier otro dominio, puerto, usuario o esquema distinto de https, no.
 */
public final class EnlaceDrive {

    private static final Set<String> DOMINIOS = Set.of("drive.google.com", "docs.google.com");
    private static final int MAXIMO = 2048;

    private EnlaceDrive() { }

    public static boolean valido(String enlace) {
        if (enlace == null || enlace.isBlank() || enlace.length() > MAXIMO || enlace.chars().anyMatch(Character::isWhitespace)) {
            return false;
        }
        try {
            URI uri = URI.create(enlace);
            return "https".equals(uri.getScheme()) && DOMINIOS.contains(uri.getHost()) && uri.getUserInfo() == null
                    && uri.getPort() == -1 && uri.getRawPath() != null && uri.getRawPath().length() > 1;
        } catch (IllegalArgumentException error) {
            return false;
        }
    }
}
