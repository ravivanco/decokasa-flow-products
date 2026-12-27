/**
 * Formatos admitidos (ADR-0026 y ADR-0038): solo ayudan al elegir. El servidor decide por la extensión, el tipo y el
 * contenido (`FormatoArchivo.EXTENSIONES_CON_COMPRIMIDOS`; mantener ambas listas iguales) y responde 415
 * TIPO_ARCHIVO_NO_ACEPTADO si no corresponde.
 */
const BASE = ['.pdf', '.docx', '.doc', '.xlsx', '.xls', '.pptx', '.ppt', '.csv', '.txt', '.jpg', '.jpeg', '.png'];
// Desde V46 todas las etapas admiten comprimidos; la etapa lo sigue diciendo (`admiteComprimidos`).
const COMPRIMIDOS = ['.zip', '.rar', '.7z'];

export function formatosAceptados(admiteComprimidos: boolean): string[] {
  return admiteComprimidos ? [...BASE, ...COMPRIMIDOS] : BASE;
}

export function descripcionFormatos(admiteComprimidos: boolean): string {
  return admiteComprimidos
    ? 'PDF, Word, Excel, PowerPoint, CSV, TXT, JPG, PNG, ZIP, RAR o 7Z'
    : 'PDF, Word, Excel, PowerPoint, CSV, TXT, JPG o PNG';
}
