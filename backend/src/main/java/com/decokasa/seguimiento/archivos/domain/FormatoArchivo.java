package com.decokasa.seguimiento.archivos.domain;

import java.util.Locale;
import java.util.Set;

/**
 * Formatos admitidos (ADR-0026, aprobados por Richard el 2026-10-24): PDF, Excel, CSV e imágenes de evidencia;
 * desde ADR-0038 (reunión del 2026-12-18) también Word, PowerPoint, TXT y 7Z, y los comprimidos en todas las etapas. El
 * servidor decide por la extensión del nombre, el tipo declarado (si llega) y el contenido técnico; el filtro del
 * navegador solo ayuda. No se interpreta el contenido comercial. Java puro (R1).
 */
public enum FormatoArchivo {
    PDF("application/pdf", Set.of("pdf"), Set.of("application/pdf", "application/x-pdf")),
    XLSX("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", Set.of("xlsx"),
            Set.of("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/zip",
                    "application/x-zip-compressed")),
    XLS("application/vnd.ms-excel", Set.of("xls"), Set.of("application/vnd.ms-excel", "application/msexcel",
            "application/x-msexcel", "application/x-excel", "application/x-ole-storage")),
    // Windows con Excel instalado declara los CSV como application/vnd.ms-excel; no es un error del usuario.
    CSV("text/csv", Set.of("csv"), Set.of("text/csv", "text/plain", "application/csv", "text/comma-separated-values",
            "application/vnd.ms-excel", "text/x-csv", "application/x-csv")),
    JPEG("image/jpeg", Set.of("jpg", "jpeg"), Set.of("image/jpeg", "image/pjpeg", "image/jpg")),
    PNG("image/png", Set.of("png"), Set.of("image/png", "image/x-png")),
    // ADR-0038 (reunión del 2026-12-18): Word, PowerPoint y texto, sin macros.
    DOCX("application/vnd.openxmlformats-officedocument.wordprocessingml.document", Set.of("docx"),
            Set.of("application/vnd.openxmlformats-officedocument.wordprocessingml.document", "application/zip",
                    "application/x-zip-compressed")),
    DOC("application/msword", Set.of("doc"), Set.of("application/msword", "application/x-ole-storage")),
    PPTX("application/vnd.openxmlformats-officedocument.presentationml.presentation", Set.of("pptx"),
            Set.of("application/vnd.openxmlformats-officedocument.presentationml.presentation", "application/zip",
                    "application/x-zip-compressed")),
    PPT("application/vnd.ms-powerpoint", Set.of("ppt"), Set.of("application/vnd.ms-powerpoint",
            "application/mspowerpoint", "application/x-ole-storage")),
    TXT("text/plain", Set.of("txt"), Set.of("text/plain")),
    // V42 (2026-11-29): comprimidos, solo en las etapas que los admiten (Codificación). Se guardan tal cual.
    ZIP("application/zip", Set.of("zip"), Set.of("application/zip", "application/x-zip-compressed",
            "application/x-zip", "multipart/x-zip"), true),
    RAR("application/vnd.rar", Set.of("rar"), Set.of("application/vnd.rar", "application/x-rar-compressed",
            "application/x-rar"), true),
    SIETE_Z("application/x-7z-compressed", Set.of("7z"), Set.of("application/x-7z-compressed", "application/x-7z"),
            true);

    /** Para el atributo {@code accept} del navegador y los mensajes. */
    public static final String EXTENSIONES = ".pdf,.xlsx,.xls,.csv,.jpg,.jpeg,.png,.docx,.doc,.pptx,.ppt,.txt";
    /** Las de siempre más ZIP, RAR y 7Z, en las etapas que admiten comprimidos (V42; todas desde V46, ADR-0038). */
    public static final String EXTENSIONES_CON_COMPRIMIDOS = EXTENSIONES + ",.zip,.rar,.7z";

    private final String mime;
    private final Set<String> extensiones;
    private final Set<String> tiposDeclarados;
    private final boolean comprimido;

    FormatoArchivo(String mime, Set<String> extensiones, Set<String> tiposDeclarados) {
        this(mime, extensiones, tiposDeclarados, false);
    }

    FormatoArchivo(String mime, Set<String> extensiones, Set<String> tiposDeclarados, boolean comprimido) {
        this.mime = mime;
        this.extensiones = extensiones;
        this.tiposDeclarados = tiposDeclarados;
        this.comprimido = comprimido;
    }

    /** ZIP o RAR: solo se aceptan en etapas que admiten comprimidos (V42). */
    public boolean comprimido() {
        return comprimido;
    }

    /**
     * Formato según el nombre, comprobando que la etapa lo admita: los comprimidos solo donde la definición del flujo lo
     * dice (Codificación, V42).
     *
     * @throws TipoArchivoNoAceptado si el formato no se admite o es comprimido y la etapa no los acepta
     */
    public static FormatoArchivo desdeNombre(String nombreOriginal, boolean admiteComprimidos) {
        FormatoArchivo formato = buscar(nombreOriginal);
        if (formato.comprimido && !admiteComprimidos) {
            throw new TipoArchivoNoAceptado();
        }
        return formato;
    }

    /** Tipo MIME canónico que se guarda (adjunto.tipo_detectado) y se usa al copiar a Drive. */
    public String mime() {
        return mime;
    }

    /**
     * Formato según la extensión del nombre original, sin distinguir mayúsculas. Sin indicación de la etapa, los
     * comprimidos (ZIP y RAR) no se admiten: solo {@link #desdeNombre(String, boolean)} los acepta (V42).
     *
     * @throws TipoArchivoNoAceptado si no tiene extensión o no es una de las admitidas
     */
    public static FormatoArchivo desdeNombre(String nombreOriginal) {
        return desdeNombre(nombreOriginal, false);
    }

    private static FormatoArchivo buscar(String nombreOriginal) {
        // Sin recortar a 255 caracteres (Adjunto.limpiarNombre): un nombre largo no debe perder su extensión.
        String nombre = nombreOriginal == null ? "" : nombreOriginal;
        nombre = nombre.substring(Math.max(nombre.lastIndexOf('/'), nombre.lastIndexOf('\\')) + 1).strip();
        int punto = nombre.lastIndexOf('.');
        if (punto < 1 || punto == nombre.length() - 1) {
            throw new TipoArchivoNoAceptado();
        }
        String extension = nombre.substring(punto + 1).strip().toLowerCase(Locale.ROOT);
        for (FormatoArchivo formato : values()) {
            if (formato.extensiones.contains(extension)) {
                return formato;
            }
        }
        throw new TipoArchivoNoAceptado();
    }

    /**
     * Comprueba el {@code Content-Type} que declaró el navegador, si llegó. Vacío o {@code application/octet-stream}
     * (navegadores sin asociación del tipo) no dicen nada y se aceptan; el contenido se comprueba aparte.
     *
     * @throws TipoArchivoNoAceptado si el tipo declarado contradice la extensión
     */
    public void exigirTipoDeclarado(String tipoDeclarado) {
        if (tipoDeclarado == null) {
            return;
        }
        String tipo = tipoDeclarado.split(";", 2)[0].strip().toLowerCase(Locale.ROOT);
        if (tipo.isEmpty() || tipo.equals("application/octet-stream") || tiposDeclarados.contains(tipo)) {
            return;
        }
        throw new TipoArchivoNoAceptado();
    }
}
