import { waitFor } from '@testing-library/react';
import { http, HttpResponse } from 'msw';
import { describe, expect, it } from 'vitest';
import { admin } from '@/test/apiFicticia';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';

// La pantalla «Correos» (registro de notificaciones de la fase 3, B2) se retiró de la interfaz el 2026-10-27: las
// notificaciones y Gmail siguen en el servidor. Su dirección antigua lleva al Inicio y no consulta el registro.
describe('Pantalla «Correos» retirada', () => {
  it('/notificaciones lleva al Inicio sin pedir el registro de correos', async () => {
    let consultas = 0;
    servidor.use(http.get('*/api/v1/notificaciones', () => { consultas++; return HttpResponse.json({}); }));

    const app = abrirConSesion(admin, '/notificaciones');

    await waitFor(() => expect(app.router.state.location.pathname).toBe('/inicio'));
    expect(consultas).toBe(0);
  });
});
