package com.decokasa.seguimiento.archivos.domain;

import com.decokasa.seguimiento.compartido.domain.CodigoError;
import com.decokasa.seguimiento.compartido.domain.ErrorDeDominio;

/** Mensajes cerrados: sin rutas, contenido del archivo, errores SQL o causas de infraestructura. */
public final class ProblemaCarga extends ErrorDeDominio {
    private static final long serialVersionUID = 1L;
    /** Solo para el registro del servidor (nombres de las comprobaciones que fallaron); nunca llega a la respuesta. */
    private final String diagnostico;
    private ProblemaCarga(CodigoError codigo, String mensaje) { this(codigo,mensaje,""); }
    private ProblemaCarga(CodigoError codigo, String mensaje, String diagnostico) {
        super(codigo,mensaje);
        this.diagnostico=diagnostico==null ? "" : diagnostico;
    }
    public static ProblemaCarga conflicto() {
        return conflicto("");
    }
    /**
     * Igual que {@link #conflicto()}, con el detalle de qué no coincidió para el registro. El detalle no lleva
     * identificadores, enlaces, nombres ni contenido: solo nombres de comprobaciones, tamaños y tipos.
     */
    public static ProblemaCarga conflicto(String diagnostico) {
        return new ProblemaCarga(CodigoError.CARGA_CONFLICTO,"La carga o el fragmento no coincide con lo ya confirmado. Consulta su progreso antes de continuar.",diagnostico);
    }
    public String diagnostico() { return diagnostico; }
    public static ProblemaCarga incompleta() {
        return new ProblemaCarga(CodigoError.CARGA_INCOMPLETA,"Todavía faltan bytes del archivo. Continúa la carga antes de completarla.");
    }
    public static ProblemaCarga ocupada() {
        return new ProblemaCarga(CodigoError.CARGA_OCUPADA,"Esta carga está siendo atendida. Consulta el progreso y vuelve a intentarlo.");
    }
    /** ADR-0034: la sesión reanudable de Drive caducó o se descartó; la carga vuelve a empezar desde el byte 0. */
    public static ProblemaCarga reiniciada() {
        return new ProblemaCarga(CodigoError.CARGA_CONFLICTO,"La sesión con Google Drive caducó y esta carga se reinició. Vuelve a pulsar Subir con el mismo archivo; empezará desde el principio sin duplicar el documento.");
    }
    public static ProblemaCarga almacenamiento() {
        return new ProblemaCarga(CodigoError.CARGA_ALMACENAMIENTO,"No se pudo conservar o recuperar la carga. No se ha confirmado un adjunto nuevo. Avisa al administrador si persiste.");
    }
}
