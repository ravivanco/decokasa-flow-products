package com.decokasa.seguimiento.flujos.adapter.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Tabla definicion_etapa de V2. Solo lectura. */
@Entity
@Immutable
@Table(name = "definicion_etapa")
public class DefinicionEtapaEntity {

    @Id
    private UUID id;

    @Column(name = "flujo_id")
    private UUID flujoId;

    @Column(name = "numero")
    private short numero;

    @Column(name = "nombre")
    private String nombre;

    @Column(name = "rol_codigo")
    private String rolCodigo;

    @Column(name = "plazo_estado")
    private String plazoEstado;

    @Column(name = "plazo_cantidad")
    private Integer plazoCantidad;

    @Column(name = "plazo_tipo")
    private String plazoTipo;

    @Column(name = "automatica")
    private boolean automatica;

    @Column(name = "revisa_etapa")
    private Short revisaEtapa;

    // V11 (ADR-0018): etapa de llegada a aduana.
    @Column(name = "registra_llegada")
    private boolean registraLlegada;

    // V25 (ADR-0030): duración de referencia para estimar; no es un plazo.
    @Column(name = "estimacion_cantidad")
    private Integer estimacionCantidad;

    @Column(name = "estimacion_tipo")
    private String estimacionTipo;

    @Column(name = "estimacion_fuente")
    private String estimacionFuente;

    // V32: fases visuales y atributos de embarque.
    @Column(name = "fase_numero")
    private Short faseNumero;

    @Column(name = "fase_nombre")
    private String faseNombre;

    @Column(name = "gestiona_embarques")
    private boolean gestionaEmbarques;

    @Column(name = "aprueba_embarques")
    private boolean apruebaEmbarques;

    @Column(name = "checklist_documentos")
    private boolean checklistDocumentos;

    @Column(name = "admite_comprimidos")
    private boolean admiteComprimidos;

    protected DefinicionEtapaEntity() {
    }

    UUID getFlujoId() {
        return flujoId;
    }

    short getNumero() {
        return numero;
    }

    String getNombre() {
        return nombre;
    }

    String getRolCodigo() {
        return rolCodigo;
    }

    String getPlazoEstado() {
        return plazoEstado;
    }

    Integer getPlazoCantidad() {
        return plazoCantidad;
    }

    String getPlazoTipo() {
        return plazoTipo;
    }

    boolean isAutomatica() {
        return automatica;
    }

    Short getRevisaEtapa() {
        return revisaEtapa;
    }

    boolean isRegistraLlegada() {
        return registraLlegada;
    }

    Integer getEstimacionCantidad() {
        return estimacionCantidad;
    }

    String getEstimacionTipo() {
        return estimacionTipo;
    }

    String getEstimacionFuente() {
        return estimacionFuente;
    }

    Short getFaseNumero() {
        return faseNumero;
    }

    String getFaseNombre() {
        return faseNombre;
    }

    boolean isGestionaEmbarques() {
        return gestionaEmbarques;
    }

    boolean isApruebaEmbarques() {
        return apruebaEmbarques;
    }

    boolean isChecklistDocumentos() {
        return checklistDocumentos;
    }

    boolean isAdmiteComprimidos() {
        return admiteComprimidos;
    }
}
