import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

/**
 * Testes da versão REVISADA (pasta revisado/).
 *
 * <p>Os cenários ctNN repetem as entradas usadas no original (mesmos IDs) com o
 * resultado esperado pela regra corrigida. Os cenários defNN são exatamente os
 * mesmos que falham no legado e aqui comprovam as correções. Os cenários revNN
 * cobrem as validações novas.</p>
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ProcessadorPedidosRevisadoTest {

    private static final double DELTA = 1e-9;
    private ProcessadorPedidos p;

    @Before
    public void setUp() {
        p = new ProcessadorPedidos();
    }

    // ------------------------------------------------ calcularAcrescimo

    @Test
    public void ct01_C1_pixNaoTemAcrescimo() {
        assertEquals(0.0, p.calcularAcrescimo("PIX", 100.0, 1), DELTA);
    }

    @Test
    public void ct02_C2_creditoParceladoCobra8PorCento() {
        assertEquals(8.0, p.calcularAcrescimo("CREDITO", 100.0, 3), DELTA);
    }

    @Test
    public void ct03_C3_creditoAVistaCobra3PorCento() {
        assertEquals(3.0, p.calcularAcrescimo("CREDITO", 100.0, 1), DELTA);
    }

    @Test
    public void ct04_C2_limiteDuasParcelas() {
        assertEquals(8.0, p.calcularAcrescimo("CREDITO", 100.0, 2), DELTA);
    }

    @Test // antes: aceito como à vista; agora: rejeitado
    public void ct05_parcelasZeroAgoraELancaExcecao() {
        assertThrows(IllegalArgumentException.class, () -> p.calcularAcrescimo("CREDITO", 100.0, 0));
    }

    @Test // antes: default silencioso com acréscimo 0; agora: rejeitado
    public void ct06_formaDesconhecidaAgoraLancaExcecao() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> p.calcularAcrescimo("BOLETO", 100.0, 1));
        assertTrue(e.getMessage().contains("não suportada"));
    }

    @Test // antes: "pix" caía no default; agora é normalizado
    public void ct07_pixMinusculoENormalizado() {
        assertEquals(0.0, p.calcularAcrescimo(" pix ", 100.0, 1), DELTA);
        assertEquals(3.0, p.calcularAcrescimo("credito", 100.0, 1), DELTA);
    }

    @Test // antes: NullPointerException; agora: exceção de validação com mensagem clara
    public void ct08_pagamentoNuloLancaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () -> p.calcularAcrescimo(null, 100.0, 1));
    }

    // ------------------------------------------------ processar (mesmas entradas do original)

    @Test
    public void ct09_vipAcimaDoLimiteComPix() {
        assertTrue(p.processar(new double[]{150.0}, "PIX", true, 1));
        assertEquals(135.0, p.getUltimoTotal(), DELTA);
        assertNull(p.getMotivoRecusa());
    }

    @Test
    public void ct12_vipAbaixoDoLimiteSemDesconto() {
        assertTrue(p.processar(new double[]{80.0}, "PIX", true, 1));
        assertEquals(80.0, p.getUltimoTotal(), DELTA);
    }

    @Test
    public void ct13_precosNuloERecusadoComMotivo() {
        assertFalse(p.processar(null, "PIX", false, 1));
        assertEquals("Pedido sem itens.", p.getMotivoRecusa());
    }

    @Test
    public void ct14_pagamentoNuloERecusadoComMotivo() {
        assertFalse(p.processar(new double[]{150.0}, null, true, 1));
        assertEquals("Forma de pagamento não informada.", p.getMotivoRecusa());
    }

    @Test
    public void ct17_limiteVipCemExato() {
        assertTrue(p.processar(new double[]{100.0}, "PIX", true, 1));
        assertEquals(100.0, p.getUltimoTotal(), DELTA);
        assertTrue(p.processar(new double[]{100.01}, "PIX", true, 1));
        assertEquals(90.01, p.getUltimoTotal(), DELTA); // 90,009 arredondado para 2 casas
    }

    @Test
    public void ct18_interacaoVipComCreditoParcelado() {
        assertTrue(p.processar(new double[]{120.0, 80.0}, "CREDITO", true, 3));
        assertEquals(194.40, p.getUltimoTotal(), DELTA);
    }

    // ------------------------------------------------ defeitos do legado (agora corrigidos)

    @Test
    public void def01_pedidoInvalidoAposAprovadoDeveSerRecusado() {
        assertTrue(p.processar(new double[]{50.0}, "PIX", false, 1));
        assertFalse(p.processar(null, "PIX", false, 1));
        assertFalse(p.isAprovado());
    }

    @Test
    public void def02_totalNaoDeveVazarDoPedidoAnterior() {
        p.processar(new double[]{50.0}, "PIX", false, 1);
        p.processar(new double[]{999.0}, null, false, 1);
        assertEquals(0.0, p.getUltimoTotal(), DELTA);
    }

    @Test
    public void def03_carrinhoVazioDeveSerRecusado() {
        assertFalse(p.processar(new double[]{}, "PIX", false, 1));
        assertEquals("Pedido sem itens.", p.getMotivoRecusa());
    }

    @Test
    public void def04_precoNegativoDeveRecusarPedido() {
        assertFalse(p.processar(new double[]{-5.0, 150.0}, "PIX", false, 1));
        assertTrue(p.getMotivoRecusa().contains("negativo"));
    }

    @Test
    public void def05_formaDePagamentoDesconhecidaDeveSerRecusada() {
        assertFalse(p.processar(new double[]{100.0}, "BOLETO", false, 1));
    }

    @Test
    public void def06_parcelasInvalidasDevemSerRecusadas() {
        assertFalse(p.processar(new double[]{100.0}, "CREDITO", false, 0));
    }

    @Test
    public void def07_precisaoMonetaria() {
        assertTrue(p.processar(new double[]{0.1, 0.2}, "PIX", false, 1));
        assertEquals(0.30, p.getUltimoTotal(), 0.0);
    }

    @Test
    public void def08_precoInfinitoDeveSerRecusado() {
        assertFalse(p.processar(new double[]{Double.POSITIVE_INFINITY}, "PIX", false, 1));
    }

    @Test
    public void def09_precoNaNDeveSerRecusado() {
        assertFalse(p.processar(new double[]{Double.NaN, 10.0}, "PIX", false, 1));
    }

    // ------------------------------------------------ validações novas (limites)

    @Test
    public void rev01_creditoEm12ParcelasEAceito() {
        assertTrue(p.processar(new double[]{100.0}, "CREDITO", false, 12));
        assertEquals(108.0, p.getUltimoTotal(), DELTA);
    }

    @Test
    public void rev02_creditoEm13ParcelasERecusado() {
        assertFalse(p.processar(new double[]{100.0}, "CREDITO", false, 13));
        assertTrue(p.getMotivoRecusa().contains("parcelas"));
    }

    @Test
    public void rev03_pixParceladoERecusado() {
        assertFalse(p.processar(new double[]{100.0}, "PIX", false, 2));
    }

    @Test
    public void rev04_pedidoSomenteComItensDeValorZeroERecusado() {
        assertFalse(p.processar(new double[]{0.0, 0.0}, "PIX", false, 1));
        assertEquals("Pedido com valor total zero.", p.getMotivoRecusa());
    }

    @Test
    public void rev05_itemGratuitoJuntoComItemPagoEAceito() {
        assertTrue(p.processar(new double[]{0.0, 10.0}, "PIX", false, 1));
        assertEquals(10.0, p.getUltimoTotal(), DELTA);
    }

    @Test // acréscimo arredondado em 2 casas (HALF_EVEN): 33,33 * 0,03 = 0,9999 -> 1,00
    public void rev06_arredondamentoDoAcrescimo() {
        assertTrue(p.processar(new double[]{33.33}, "CREDITO", false, 1));
        assertEquals(34.33, p.getUltimoTotal(), DELTA);
    }

    @Test
    public void rev07_subtotalNegativoNoCalculoDiretoELancaExcecao() {
        assertThrows(IllegalArgumentException.class, () -> p.calcularAcrescimo("CREDITO", -10.0, 1));
    }

    @Test
    public void rev08_aprovacaoAposRecusaFuncionaNormalmente() {
        assertFalse(p.processar(null, "PIX", false, 1));
        assertTrue(p.processar(new double[]{10.0}, "PIX", false, 1));
        assertTrue(p.isAprovado());
        assertNull(p.getMotivoRecusa());
        assertEquals(10.0, p.getUltimoTotal(), DELTA);
    }
}
