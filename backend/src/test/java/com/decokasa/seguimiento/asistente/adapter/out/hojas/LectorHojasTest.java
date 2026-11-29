package com.decokasa.seguimiento.asistente.adapter.out.hojas;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/** ADR-0037: el Excel se convierte en texto compacto, con los valores de las fórmulas y sin imágenes. */
class LectorHojasTest {

    private final LectorHojas lector = new LectorHojas();

    @Test
    void conviertePedidoConFormulasEnTextoCompacto() throws IOException {
        byte[] xlsx = libro("""
                <sheetData>
                  <row r="28"><c r="B28" t="s"><v>0</v></c><c r="E28" t="s"><v>1</v></c></row>
                  <row r="29"><c r="B29" t="s"><v>2</v></c><c r="E29"><v>640</v></c><c r="F29"><f>+E29*0.3</f><v>192.00000000000003</v></c></row>
                  <row r="30"><c r="B30"/></row>
                </sheetData>""", "<si><t>Código</t></si><si><t>Total</t></si><si><t>EXT10</t></si>");

        String texto = lector.texto(xlsx, "pedido.xlsx").orElseThrow();

        assertThat(texto).contains("## Hoja «Orden»")
                .contains("28: B=Código | E=Total")
                .contains("29: B=EXT10 | E=640 | F=192")
                .doesNotContain("30:")
                .doesNotContain("media");
    }

    @Test
    void ignoraLasImagenes() throws IOException {
        byte[] xlsx = libro("<sheetData><row r=\"1\"><c r=\"A1\"><v>5</v></c></row></sheetData>", "");
        assertThat(lector.texto(xlsx, "x.xlsx")).hasValue("## Hoja «Orden»\n1: A=5\n");
    }

    @Test
    void leeCsvConPuntoYComa() {
        byte[] csv = "Código;Cantidad\nEXT10;\"640\"\n".getBytes(StandardCharsets.UTF_8);
        assertThat(lector.texto(csv, "pedido.csv").orElseThrow()).contains("1: A=Código | B=Cantidad", "2: A=EXT10 | B=640");
    }

    @Test
    void rechazaLoQueNoEsHojaDeCalculo() {
        assertThat(lector.texto("%PDF-1.7".getBytes(StandardCharsets.US_ASCII), "pedido.pdf")).isEmpty();
        assertThat(lector.texto(new byte[0], "vacio.xlsx")).isEmpty();
    }

    @Test
    void rechazaXmlConDtd() throws IOException {
        byte[] xlsx = libro("<sheetData/>", "", "<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>");
        assertThat(lector.texto(xlsx, "x.xlsx")).isEmpty();
    }

    @Test
    void columnasDeExcel() {
        assertThat(LectorHojas.columna("A1")).isZero();
        assertThat(LectorHojas.columna("AB12")).isEqualTo(27);
        assertThat(LectorHojas.letra(27)).isEqualTo("AB");
    }

    private static byte[] libro(String hoja, String compartidos) throws IOException {
        return libro(hoja, compartidos, "");
    }

    private static byte[] libro(String hoja, String compartidos, String dtdLibro) throws IOException {
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(salida)) {
            escribir(zip, "xl/workbook.xml", "<?xml version=\"1.0\"?>" + dtdLibro
                    + "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"Orden\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>");
            escribir(zip, "xl/_rels/workbook.xml.rels", "<Relationships xmlns=\"http://schemas.openxmlformats.org/"
                    + "package/2006/relationships\"><Relationship Id=\"rId1\" Target=\"worksheets/sheet1.xml\"/>"
                    + "</Relationships>");
            escribir(zip, "xl/worksheets/sheet1.xml", "<worksheet xmlns=\"http://schemas.openxmlformats.org/"
                    + "spreadsheetml/2006/main\">" + hoja + "</worksheet>");
            escribir(zip, "xl/sharedStrings.xml", "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/"
                    + "2006/main\">" + compartidos + "</sst>");
            zip.putNextEntry(new ZipEntry("xl/media/image1.jpeg"));
            zip.write(new byte[1024]);
            zip.closeEntry();
        }
        return salida.toByteArray();
    }

    private static void escribir(ZipOutputStream zip, String ruta, String contenido) throws IOException {
        zip.putNextEntry(new ZipEntry(ruta));
        zip.write(contenido.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
