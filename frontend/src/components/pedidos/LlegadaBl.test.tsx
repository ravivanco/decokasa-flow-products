import '@/test/radix';
import { screen, waitFor, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { admin } from '@/test/apiFicticia';
import { accion, apiPedido, definicionFlujoA, PEDIDO_ID, pedidoDetalle } from '@/test/pedidosFicticios';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';
import { llegadaPrevista } from './SeccionEmbarques';

// Pedido de la usuaria (2026-11-29): la llegada del BL ya no se escribe; es la salida + 35 días corridos y, si cae en
// fin de semana, el lunes. La calcula el servidor; la pantalla la muestra. API ficticia.
describe('Llegada prevista del BL', () => {
  it('suma los días corridos y pasa el fin de semana al lunes', () => {
    expect(llegadaPrevista('2026-12-02', 35)).toBe('2027-01-06'); // miércoles
    expect(llegadaPrevista('2026-12-05', 35)).toBe('2027-01-11'); // sábado → lunes
    expect(llegadaPrevista('2026-12-06', 35)).toBe('2027-01-11'); // domingo → lunes
    expect(llegadaPrevista('', 35)).toBeNull();
    expect(llegadaPrevista('2026-12-02', null)).toBeNull();
  });

  it('en la gestión de BL no hay campo para escribir la llegada: se muestra la calculada', async () => {
    const flujo = { ...definicionFlujoA, etapas: definicionFlujoA.etapas.map((e) => (e.numero === 6 ? { ...e, gestionaEmbarques: true } : e)) };
    const bl = {
      id: '0193f0a0-0000-7000-8000-0000000000b1', codigo: 'BL-FICTICIO-1', fechaSalida: '2026-12-05', llegadaEstimada: '2027-01-11',
      llegadaOrigen: 'AUTOMATICA', transitoDias: 35, version: 0, bloqueado: false, estado: 'SIN_PACKING_LIST', packingList: null,
      versiones: [], pedidos: [], enAprobacionEn: [], revisionPendiente: false, aprobadoEnVersion: null, importadora: 'DECOKASA',
    };
    servidor.use(...apiPedido(pedidoDetalle({ etapaActual: 6, acciones: [accion('APROBAR', 7)] })).manejadores);
    servidor.use(
      http.get('*/api/v1/flujos/EC/A', () => HttpResponse.json(flujo)),
      http.get(`*/api/v1/pedidos/${PEDIDO_ID}/embarques`, () => HttpResponse.json({
        gestionaEmbarques: true, apruebaEmbarques: false, puedeEditar: true, puedeRevisar: false, transitoDias: 35, bls: [bl], envios: [],
      })),
    );
    abrirConSesion(admin, `/pedidos/${PEDIDO_ID}`);

    const tarjeta = await screen.findByRole('article', { name: 'BL BL-FICTICIO-1' });
    expect(within(tarjeta).getByLabelText('Fecha de salida')).toHaveValue('2026-12-05');
    expect(within(tarjeta).queryByLabelText('Llegada estimada')).not.toBeInTheDocument();
    await waitFor(() => expect(within(tarjeta).getByTestId(`llegada-${bl.id}`)).toHaveTextContent('11/01/2027'));
    expect(within(tarjeta).getByText(/Salida \+ 35 días; si cae en fin de semana, el lunes/)).toBeInTheDocument();
    // V44: «Importadora» pasa a «Proveedor», con la lista que mantiene la admin.
    const proveedor = within(tarjeta).getByLabelText('Proveedor');
    await waitFor(() => expect(within(proveedor).getAllByRole('option').map((o) => o.textContent))
      .toEqual(['Elige el proveedor', 'DECOKASA', 'Latinoamérica']));
    expect(proveedor).toHaveValue('DECOKASA');
  });
});
