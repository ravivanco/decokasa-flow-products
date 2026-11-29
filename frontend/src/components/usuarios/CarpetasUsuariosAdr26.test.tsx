import { screen } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { admin, mario } from '@/test/apiFicticia';
import { apiPedido, PEDIDO_ID, pedidoDetalle } from '@/test/pedidosFicticios';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';

// ADR-0027: la carpeta de Drive del pedido la crea el servidor al crear el pedido. Desde el 2026-10-27 (Richard) el
// detalle ya no muestra el recuadro «Carpeta de Drive del pedido» ni permite programarla: no la consulta ni la escribe,
// tampoco para el admin. HTTP simulado, sin Google.
const url = '*/api/v1/pedidos/' + PEDIDO_ID + '/carpeta-drive';

describe('Carpeta de Drive del pedido (ADR-0027), recuadro retirado', () => {
  it.each([['admin', admin], ['marketing', mario]])(
    'con %s el detalle no muestra la carpeta ni la consulta ni la programa', async (_rol, usuario) => {
      let lecturas = 0, escrituras = 0;
      servidor.use(...apiPedido(pedidoDetalle()).manejadores);
      servidor.use(
        http.get(url, () => { lecturas++; return HttpResponse.json({}); }),
        http.post(url, () => { escrituras++; return HttpResponse.json({}); }),
      );

      abrirConSesion(usuario, '/pedidos/' + PEDIDO_ID);
      await screen.findByRole('button', { name: /^Ver historial/ });

      expect(screen.queryByRole('region', { name: 'Carpeta de Drive del pedido' })).not.toBeInTheDocument();
      expect(screen.queryByRole('button', { name: /la carpeta/ })).not.toBeInTheDocument();
      expect(lecturas).toBe(0);
      expect(escrituras).toBe(0);
    });
});
