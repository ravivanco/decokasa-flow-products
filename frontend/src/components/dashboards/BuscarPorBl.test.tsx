import '@/test/radix';
import { screen, within } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { ana, problema } from '@/test/apiFicticia';
import { apiPedido, definicionFlujoA, PEDIDO_ID, pedidoDetalle } from '@/test/pedidosFicticios';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';

// Búsqueda por BL (2026-11-29): cualquier rol con sesión, en el país activo; muestra el cronograma de cada pedido.
describe('Buscar por BL en el Inicio', () => {
  it('muestra las fechas del BL, sus pedidos y despliega el cronograma', async () => {
    const consultas: URLSearchParams[] = [];
    servidor.use(...apiPedido(pedidoDetalle()).manejadores);
    servidor.use(
      http.get('*/api/v1/flujos/EC/A', () => HttpResponse.json(definicionFlujoA)),
      http.get('*/api/v1/pedidos/por-bl', ({ request }) => {
        consultas.push(new URL(request.url).searchParams);
        return HttpResponse.json({
          codigo: 'BL-001', pais: 'EC', fechaSalida: '2026-12-05', llegadaEstimada: '2027-01-11', importadora: 'DECOKASA',
          pedidos: [{ id: PEDIDO_ID, numero: 'DK-EC-2026-0001', nombre: 'Pedido ficticio', tipoFlujo: 'A', etapaActual: 6,
            nombreEtapaActual: 'Embarque', finalizado: false }],
        });
      }),
    );
    const app = abrirConSesion({ ...ana, roles: ['logistica'] }, '/inicio');

    const buscador = await screen.findByRole('search', { name: 'Buscar por BL' });
    await app.usuario.type(within(buscador).getByLabelText('Código del BL'), 'bl-001');
    await app.usuario.click(within(buscador).getByRole('button', { name: 'Buscar BL' }));

    const bl = await screen.findByRole('region', { name: 'BL BL-001' });
    expect(consultas[0].get('codigo')).toBe('bl-001');
    expect(consultas[0].get('pais')).toBe('EC');
    expect(within(bl).getByText('05/12/2026')).toBeInTheDocument();
    expect(within(bl).getByText('11/01/2027')).toBeInTheDocument();
    expect(within(bl).getByRole('link', { name: 'DK-EC-2026-0001' })).toHaveAttribute('href', `/pedidos/${PEDIDO_ID}`);
    expect(within(bl).getByText('A6 · Embarque')).toBeInTheDocument();
    // Con un solo pedido, su cronograma se abre solo; el botón lo pliega y lo vuelve a abrir.
    expect(await within(bl).findByRole('heading', { name: 'Cronograma de llegada' })).toBeInTheDocument();
    await app.usuario.click(within(bl).getByRole('button', { name: 'Cronograma' }));
    expect(within(bl).queryByRole('heading', { name: 'Cronograma de llegada' })).not.toBeInTheDocument();
  });

  it('un BL que no existe en el país activo lo dice sin mostrar nada más', async () => {
    servidor.use(http.get('*/api/v1/pedidos/por-bl', () => problema(404, 'NO_ENCONTRADO', 'No hay un BL con ese código.')));
    const app = abrirConSesion(ana, '/inicio');

    const buscador = await screen.findByRole('search', { name: 'Buscar por BL' });
    await app.usuario.type(within(buscador).getByLabelText('Código del BL'), 'BL-NADA');
    await app.usuario.click(within(buscador).getByRole('button', { name: 'Buscar BL' }));

    expect(await screen.findByText('No hay un BL con ese código en este país.')).toBeInTheDocument();
    expect(screen.queryByRole('region', { name: /^BL / })).not.toBeInTheDocument();
  });
});
