package com.decokasa.seguimiento.asistente.adapter.out.hojas;

import com.decokasa.seguimiento.asistente.application.port.out.TextoDeHojas;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

/**
 * Lector mínimo de .xlsx y .csv sin dependencias (ADR-0037), el mismo criterio que el visor del navegador
 * ({@code lib/hojaCalculo.ts}): solo valores (el resultado guardado de cada fórmula), ninguna imagen, sin macros. El XML se
 * analiza sin DTD ni entidades externas, y cada parte del ZIP tiene un tamaño máximo (archivos «bomba»).
 *
 * <p>Formato de salida, una línea por fila con datos: {@code 29: B=EXT10 | D=EXT 02 /10 | E=640 | F=192}. Así la IA ve
 * la posición de cada valor (columna y fila) con muy pocos tokens.
 */
public final class LectorHojas implements TextoDeHojas {

    static final int MAX_FILAS = 1_500;
    static final int MAX_COLUMNAS = 60;
    static final int MAX_CARACTERES = 60_000;
    private static final long MAX_PARTE = 25L * 1024 * 1024;

    @Override
    public Optional<String> texto(byte[] contenido, String nombre) {
        if (contenido == null || contenido.length == 0) {
            return Optional.empty();
        }
        String minusculas = nombre == null ? "" : nombre.toLowerCase(Locale.ROOT);
        try {
            if (contenido.length > 4 && contenido[0] == 'P' && contenido[1] == 'K') {
                return xlsx(contenido).filter(texto -> !texto.isBlank());
            }
            if (minusculas.endsWith(".csv") || minusculas.endsWith(".txt")) {
                return Optional.of(csv(new String(contenido, StandardCharsets.UTF_8))).filter(t -> !t.isBlank());
            }
        } catch (IOException | ParserConfigurationException | SAXException | RuntimeException ilegible) {
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static Optional<String> xlsx(byte[] contenido)
            throws IOException, ParserConfigurationException, SAXException {
        Map<String, byte[]> partes = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(contenido))) {
            ZipEntry entrada;
            while ((entrada = zip.getNextEntry()) != null) {
                String ruta = entrada.getName();
                if (entrada.isDirectory() || !(ruta.endsWith(".xml") || ruta.endsWith(".rels"))
                        || ruta.startsWith("xl/media/") || ruta.startsWith("xl/drawings/")) {
                    continue;
                }
                byte[] datos = zip.readNBytes((int) MAX_PARTE + 1);
                if (datos.length > MAX_PARTE) {
                    throw new IOException("Parte demasiado grande");
                }
                partes.put(ruta, datos);
            }
        }
        if (!partes.containsKey("xl/workbook.xml")) {
            return Optional.empty();
        }
        DocumentBuilder lector = lectorSeguro();
        List<String> compartidos = new ArrayList<>();
        if (partes.containsKey("xl/sharedStrings.xml")) {
            Document documento = lector.parse(new ByteArrayInputStream(partes.get("xl/sharedStrings.xml")));
            for (Element si : hijos(documento.getDocumentElement(), "si")) {
                StringBuilder texto = new StringBuilder();
                for (Element t : descendientes(si, "t")) {
                    if (!"rPh".equals(nombreLocal(t.getParentNode()))) {
                        texto.append(t.getTextContent());
                    }
                }
                compartidos.add(texto.toString());
            }
        }
        Map<String, String> destinos = new HashMap<>();
        if (partes.containsKey("xl/_rels/workbook.xml.rels")) {
            Document rels = lector.parse(new ByteArrayInputStream(partes.get("xl/_rels/workbook.xml.rels")));
            for (Element relacion : descendientes(rels.getDocumentElement(), "Relationship")) {
                destinos.put(relacion.getAttribute("Id"), relacion.getAttribute("Target"));
            }
        }
        Document libro = lector.parse(new ByteArrayInputStream(partes.get("xl/workbook.xml")));
        StringBuilder salida = new StringBuilder();
        int indice = 0;
        for (Element hoja : descendientes(libro.getDocumentElement(), "sheet")) {
            indice++;
            String relacion = hoja.getAttributeNS(
                    "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id");
            String destino = destinos.getOrDefault(relacion, "worksheets/sheet" + indice + ".xml");
            String ruta = destino.startsWith("/") ? destino.substring(1) : "xl/" + destino.replaceFirst("^\\./", "");
            byte[] datos = partes.get(ruta);
            if (datos == null) {
                continue;
            }
            salida.append("## Hoja «").append(hoja.getAttribute("name")).append("»\n");
            Document documento = lector.parse(new ByteArrayInputStream(datos));
            int filas = 0;
            for (Element fila : descendientes(documento.getDocumentElement(), "row")) {
                if (++filas > MAX_FILAS) {
                    salida.append("(… más filas no incluidas)\n");
                    break;
                }
                TreeMap<Integer, String> celdas = new TreeMap<>();
                for (Element celda : hijos(fila, "c")) {
                    String referencia = celda.getAttribute("r");
                    int columna = columna(referencia);
                    if (columna < 0 || columna >= MAX_COLUMNAS) {
                        continue;
                    }
                    String valor = valor(celda, compartidos).replaceAll("\\s+", " ").strip();
                    if (!valor.isEmpty()) {
                        celdas.put(columna, valor);
                    }
                }
                if (celdas.isEmpty()) {
                    continue;
                }
                salida.append(fila.getAttribute("r")).append(": ");
                List<String> partesFila = new ArrayList<>();
                celdas.forEach((columna, valor) -> partesFila.add(letra(columna) + "=" + valor));
                salida.append(String.join(" | ", partesFila)).append('\n');
                if (salida.length() > MAX_CARACTERES) {
                    salida.setLength(MAX_CARACTERES);
                    salida.append("\n(… texto recortado)\n");
                    return Optional.of(salida.toString());
                }
            }
        }
        return Optional.of(salida.toString());
    }

    private static String valor(Element celda, List<String> compartidos) {
        String tipo = celda.getAttribute("t");
        List<Element> v = hijos(celda, "v");
        String crudo = v.isEmpty() ? "" : v.get(0).getTextContent();
        switch (tipo) {
            case "s":
                try {
                    int posicion = Integer.parseInt(crudo.strip());
                    return posicion >= 0 && posicion < compartidos.size() ? compartidos.get(posicion) : "";
                } catch (NumberFormatException invalido) {
                    return "";
                }
            case "inlineStr":
                StringBuilder texto = new StringBuilder();
                for (Element t : descendientes(celda, "t")) {
                    texto.append(t.getTextContent());
                }
                return texto.toString();
            case "b":
                return "1".equals(crudo) ? "VERDADERO" : "FALSO";
            case "e":
                return "";
            default:
                return numero(crudo);
        }
    }

    /** 192.00000000000003 → 192; 0.3 se conserva. */
    private static String numero(String crudo) {
        try {
            double valor = Double.parseDouble(crudo);
            double redondeado = Math.round(valor * 10_000d) / 10_000d;
            if (redondeado == Math.rint(redondeado) && Math.abs(redondeado) < 1e15) {
                return Long.toString((long) redondeado);
            }
            return Double.toString(redondeado);
        } catch (NumberFormatException texto) {
            return crudo;
        }
    }

    private static String csv(String texto) {
        String primera = texto.lines().findFirst().orElse("");
        char separador = primera.chars().filter(c -> c == ';').count() > primera.chars().filter(c -> c == ',').count()
                ? ';' : ',';
        StringBuilder salida = new StringBuilder("## Hoja «CSV»\n");
        int numero = 0;
        for (String linea : texto.lines().toList()) {
            if (++numero > MAX_FILAS || salida.length() > MAX_CARACTERES) {
                salida.append("(… más filas no incluidas)\n");
                break;
            }
            List<String> campos = campos(linea, separador);
            List<String> partesFila = new ArrayList<>();
            for (int c = 0; c < campos.size() && c < MAX_COLUMNAS; c++) {
                String valor = campos.get(c).strip();
                if (!valor.isEmpty()) {
                    partesFila.add(letra(c) + "=" + valor);
                }
            }
            if (!partesFila.isEmpty()) {
                salida.append(numero).append(": ").append(String.join(" | ", partesFila)).append('\n');
            }
        }
        return salida.toString();
    }

    private static List<String> campos(String linea, char separador) {
        List<String> campos = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean comillas = false;
        for (int i = 0; i < linea.length(); i++) {
            char c = linea.charAt(i);
            if (comillas) {
                if (c == '"' && i + 1 < linea.length() && linea.charAt(i + 1) == '"') {
                    campo.append('"');
                    i++;
                } else if (c == '"') {
                    comillas = false;
                } else {
                    campo.append(c);
                }
            } else if (c == '"') {
                comillas = true;
            } else if (c == separador) {
                campos.add(campo.toString());
                campo.setLength(0);
            } else {
                campo.append(c);
            }
        }
        campos.add(campo.toString());
        return campos;
    }

    /** "AB12" → 27; -1 si no es una referencia. */
    static int columna(String referencia) {
        int n = 0;
        int letras = 0;
        for (char c : referencia.toCharArray()) {
            if (c >= 'A' && c <= 'Z') {
                n = n * 26 + (c - 'A' + 1);
                letras++;
            } else {
                break;
            }
        }
        return letras == 0 ? -1 : n - 1;
    }

    static String letra(int indice) {
        StringBuilder texto = new StringBuilder();
        int n = indice + 1;
        while (n > 0) {
            int resto = (n - 1) % 26;
            texto.insert(0, (char) ('A' + resto));
            n = (n - 1) / 26;
        }
        return texto.toString();
    }

    private static DocumentBuilder lectorSeguro() throws ParserConfigurationException {
        DocumentBuilderFactory fabrica = DocumentBuilderFactory.newInstance();
        fabrica.setNamespaceAware(true);
        fabrica.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        fabrica.setFeature("http://xml.org/sax/features/external-general-entities", false);
        fabrica.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
        fabrica.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        fabrica.setXIncludeAware(false);
        fabrica.setExpandEntityReferences(false);
        return fabrica.newDocumentBuilder();
    }

    private static String nombreLocal(Node nodo) {
        return nodo == null ? "" : nodo.getLocalName() != null ? nodo.getLocalName() : nodo.getNodeName();
    }

    private static List<Element> hijos(Element padre, String nombre) {
        List<Element> lista = new ArrayList<>();
        for (Node nodo = padre.getFirstChild(); nodo != null; nodo = nodo.getNextSibling()) {
            if (nodo instanceof Element elemento && nombre.equals(nombreLocal(elemento))) {
                lista.add(elemento);
            }
        }
        return lista;
    }

    private static List<Element> descendientes(Element raiz, String nombre) {
        NodeList nodos = raiz.getElementsByTagNameNS("*", nombre);
        List<Element> lista = new ArrayList<>(nodos.getLength());
        for (int i = 0; i < nodos.getLength(); i++) {
            lista.add((Element) nodos.item(i));
        }
        return lista;
    }
}
