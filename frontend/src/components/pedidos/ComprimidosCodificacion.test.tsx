import '@/test/radix';
import { fireEvent, screen, waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { admin } from '@/test/apiFicticia';
import { accion, apiPedido, definicionFlujoA, PEDIDO_ID, pedidoDetalle } from '@/test/pedidosFicticios';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';

// V42 (2026-11-29): en Codificación se pueden elegir también ZIP y RAR; en las demás etapas, no. El servidor vuelve a
// decidirlo con la definición del flujo. API ficticia.
const flujoConComprimidos = {
  ...definicionFlujoA,
  etapas: definicionFlujoA.etapas.map((e) => (e.numero === 2 ? { ...e, admiteComprimidos: true } : e)),
};

function abrirEn(etapaActual: number) {
  const accionDeLaEtapa = etapaActual === 1 ? accion('ENVIAR', 2) : accion('ENVIAR', 3);
  servidor.use(...apiPedido(pedidoDetalle({ etapaActual, acciones: [accionDeLaEtapa] })).manejadores);
  // Aparte y después: dentro de una misma llamada, MSW usa el primer manejador que coincide.
  servidor.use(http.get('*/api/v1/flujos/EC/A', () => HttpResponse.json(flujoConComprimidos)));
  return abrirConSesion(admin, `/pedidos/${PEDIDO_ID}`);
}

describe('ZIP y RAR en Codificación', () => {
  it('en A2 Codificación el selector admite ZIP y RAR y lo dice', async () => {
    abrirEn(2);

    const archivo = await screen.findByLabelText('Archivo');
    // El formulario aparece antes que la definición del flujo; los formatos se ajustan al llegar.
    await waitFor(() => expect(archivo.getAttribute('accept')).toContain('.zip'));
    expect(archivo.getAttribute('accept')).toContain('.rar');
    expect(screen.getByText(/ZIP o RAR, hasta 100 MiB/)).toBeInTheDocument();
  });

  it('en una etapa que no es Codificación solo admite los formatos de siempre', async () => {
    abrirEn(1);

    const archivo = await screen.findByLabelText('Archivo');
    expect(archivo.getAttribute('accept')).toBe('.pdf,.xlsx,.xls,.csv,.jpg,.jpeg,.png');
    expect(screen.queryByText(/ZIP o RAR/)).not.toBeInTheDocument();
  });

  it('fuera de Codificación un ZIP elegido se rechaza en pantalla sin subirlo', async () => {
    abrirEn(1);

    const archivo = await screen.findByLabelText('Archivo');
    fireEvent.change(archivo, { target: { files: [new File(['PK'], 'codificacion.zip', { type: 'application/zip' })] } });

    expect(await screen.findByText(/Formato no admitido/)).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Subir o reanudar' })).toBeDisabled();
  });
});
