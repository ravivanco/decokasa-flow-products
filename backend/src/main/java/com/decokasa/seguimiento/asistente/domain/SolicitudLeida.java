package com.decokasa.seguimiento.asistente.domain;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Lo solicitado en la Orden de Pedido, tal como lo leyó la IA (ADR-0037). Los totales que declara el documento no se
 * creen: {@link #avisosDeTotales()} los compara con la suma de los productos, en código. Java puro.
 *
 * @param avisos incoherencias que la IA vio en el documento (códigos distintos entre hojas, etc.)
 */
public record SolicitudLeida(List<Producto> productos, List<Cantidad> totalesDeclarados, List<String> avisos) {

    public SolicitudLeida {
        productos = List.copyOf(productos);
        totalesDeclarados = List.copyOf(totalesDeclarados);
        avisos = List.copyOf(avisos);
    }

    /** Un producto solicitado y sus cantidades por concepto (paneles, ángulos, unidades…). */
    public record Producto(String codigo, String codigoProveedor, String descripcion, List<Cantidad> cantidades) {

        public Producto {
            Objects.requireNonNull(codigo, "codigo");
            cantidades = List.copyOf(cantidades);
        }
    }

    public record Cantidad(String concepto, BigDecimal cantidad) {

        public Cantidad {
            Objects.requireNonNull(concepto, "concepto");
            Objects.requireNonNull(cantidad, "cantidad");
        }
    }

    /** Suma de los productos por concepto, en el orden en que aparecen. */
    public List<Cantidad> totalesCalculados() {
        Map<String, Cantidad> suma = new LinkedHashMap<>();
        for (Producto producto : productos) {
            for (Cantidad cantidad : producto.cantidades()) {
                suma.merge(clave(cantidad.concepto()), cantidad,
                        (a, b) -> new Cantidad(a.concepto(), a.cantidad().add(b.cantidad())));
            }
        }
        return List.copyOf(suma.values());
    }

    /** Un total declarado por concepto que no coincide con la suma de los productos. */
    public List<String> avisosDeTotales() {
        Map<String, Cantidad> calculados = new LinkedHashMap<>();
        totalesCalculados().forEach(c -> calculados.put(clave(c.concepto()), c));
        List<String> avisos = new ArrayList<>();
        for (Cantidad declarado : totalesDeclarados) {
            Cantidad calculado = calculados.get(clave(declarado.concepto()));
            if (calculado != null && calculado.cantidad().compareTo(declarado.cantidad()) != 0) {
                avisos.add("El total de " + declarado.concepto() + " dice " + texto(declarado.cantidad())
                        + ", pero la suma de los productos da " + texto(calculado.cantidad()) + ".");
            }
        }
        return avisos;
    }

    static String clave(String concepto) {
        return concepto.strip().toLowerCase(Locale.ROOT);
    }

    static String texto(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }
}
