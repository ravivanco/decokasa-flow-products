import '@/test/radix';
import { screen, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { admin } from '@/test/apiFicticia';
import { apiPedido, PEDIDO_ID, pedidoDetalle } from '@/test/pedidosFicticios';
import { abrirConSesion } from '@/test/renderizarApp';
import { servidor } from '@/test/servidor';

// Pedido de la usuaria (2026-11-29): el cronograma de llegada se abre con un botón junto a «Ver historial» y se
// despliega arriba, en lugar de estar siempre al final del detalle. API ficticia.
describe('Botón «Cronograma» del detalle del pedido', () => {
  it('está junto a «Ver historial», empieza plegado y se despliega arriba al pulsarlo', async () => {
    servidor.use(...apiPedido(pedidoDetalle({ etapaActual: 2 })).manejadores);
    const app = abrirConSesion(admin, `/pedidos/${PEDIDO_ID}`);

    const historial = await screen.findByRole('button', { name: /^Ver historial/ });
    const boton = screen.getByRole('button', { name: 'Cronograma' });
    expect(boton.parentElement).toBe(historial.parentElement);
    expect(boton).toHaveAttribute('aria-expanded', 'false');
    expect(screen.queryByRole('heading', { name: 'Cronograma de llegada' })).not.toBeInTheDocument();

    await app.usuario.click(boton);

    expect(boton).toHaveAttribute('aria-expanded', 'true');
    const desplegado = document.getElementById('cronograma-desplegable');
    expect(desplegado).not.toBeNull();
    expect(within(desplegado as HTMLElement).getByRole('heading', { name: 'Cronograma de llegada' })).toBeInTheDocument();
    // Arriba: antes que el encabezado del pedido, no al final de la página.
    const encabezado = screen.getByRole('heading', { level: 1, name: 'DK-EC-2026-0001' });
    expect(desplegado!.compareDocumentPosition(encabezado) & Node.DOCUMENT_POSITION_FOLLOWING).toBeTruthy();
  });

  it('al pulsarlo otra vez se pliega', async () => {
    servidor.use(...apiPedido(pedidoDetalle({ etapaActual: 2 })).manejadores);
    const app = abrirConSesion(admin, `/pedidos/${PEDIDO_ID}`);

    const boton = await screen.findByRole('button', { name: 'Cronograma' });
    await app.usuario.click(boton);
    expect(await screen.findByRole('heading', { name: 'Cronograma de llegada' })).toBeInTheDocument();
    await app.usuario.click(boton);

    expect(boton).toHaveAttribute('aria-expanded', 'false');
    expect(screen.queryByRole('heading', { name: 'Cronograma de llegada' })).not.toBeInTheDocument();
  });
});
