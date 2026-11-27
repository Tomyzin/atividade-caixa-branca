import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runners.MethodSorters;

/**
 * Testes de caixa-branca do código ORIGINAL (pasta original/, sem alterações).
 *
 * <p>Dois grupos:</p>
 * <ul>
 *   <li><b>ctNN_...</b>: casos derivados dos caminhos básicos (C1..C4 e CP1..CP8) e de limites.
 *       Registram o comportamento REAL do legado (testes de caracterização) e devem PASSAR.</li>
 *   <li><b>defNN_...</b>: casos que verificam o comportamento CORRETO esperado. No legado eles
 *       FALHAM de propósito: cada falha é a evidência de um defeito apontado na análise estática.
 *       Os mesmos cenários passam na versão revisada.</li>
 * </ul>
 */
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
public class ProcessadorPedidosOriginalTest {

    private static final double DELTA = 1e-9;
    private ProcessadorPedidos p;

    @Before
    public void setUp() {
        p = new ProcessadorPedidos();
    }

    // =====================================================================
    // calcularAcrescimo — caminhos C1..C4
    // =====================================================================

    @Test // C1: switch -> case "PIX"
    public void ct01_C1_pixNaoTemAcrescimo() {
        assertEquals(0.0, p.calcularAcrescimo("PIX", 100.0, 1), DELTA);
    }

    @Test // C2: case "CREDITO", parcelas > 1 verdadeiro
    public void ct02_C2_creditoParceladoCobra8PorCento() {
        assertEquals(8.0, p.calcularAcrescimo("CREDITO", 100.0, 3), DELTA);
    }

    @Test // C3: case "CREDITO", parcelas > 1 falso
    public void ct03_C3_creditoAVistaCobra3PorCento() {
        assertEquals(3.0, p.calcularAcrescimo("CREDITO", 100.0, 1), DELTA);
    }

    @Test // C2 (limite): parcelas = 2 é o menor valor que torna "parcelas > 1" verdadeiro
    public void ct04_C2_limiteDuasParcelas() {
        assertEquals(8.0, p.calcularAcrescimo("CREDITO", 100.0, 2), DELTA);
    }

    @Test // C3 (entrada inválida aceita): parcelas = 0 cai no ramo "à vista"
    public void ct05_C3_parcelasZeroTratadaComoAVista() {
        assertEquals(3.0, p.calcularAcrescimo("CREDITO", 100.0, 0), DELTA);
    }

    @Test // C4: default — forma desconhecida não gera erro, só acréscimo zero
    public void ct06_C4_formaDesconhecidaCaiNoDefault() {
        assertEquals(0.0, p.calcularAcrescimo("BOLETO", 100.0, 1), DELTA);
    }

    @Test // C4: "pix" minúsculo não casa com "PIX" (comparação sensível a maiúsculas)
    public void ct07_C4_pixMinusculoCaiNoDefault() {
        assertEquals(0.0, p.calcularAcrescimo("pix", 100.0, 1), DELTA);
    }

    @Test(expected = NullPointerException.class) // exceção: switch sobre String nula
    public void ct08_excecao_pagamentoNuloLancaNPE() {
        p.calcularAcrescimo(null, 100.0, 1);
    }

    // =====================================================================
    // processar — caminhos CP1..CP8
    // =====================================================================

    @Test // CP1 (base): 1 iteração, preço >= 0, VIP, subtotal > 100, sem exceção, total >= 0
    public void ct09_CP1_vipAcimaDoLimiteComPix() {
        assertTrue(p.processar(new double[]{150.0}, "PIX", true, 1));
        assertEquals(135.0, p.getUltimoTotal(), DELTA);
    }

    @Test // CP2: laço não executa (vetor vazio), não VIP
    public void ct10_CP2_carrinhoVazioEAprovadoComTotalZero() {
        assertTrue(p.processar(new double[]{}, "PIX", false, 1));
        assertEquals(0.0, p.getUltimoTotal(), DELTA);
    }

    @Test // CP3: preço negativo -> ramo falso do if interno (item ignorado)
    public void ct11_CP3_precoNegativoEIgnoradoEmSilencio() {
        assertTrue(p.processar(new double[]{-5.0, 150.0}, "PIX", true, 1));
        assertEquals(135.0, p.getUltimoTotal(), DELTA);
    }

    @Test // CP4: VIP, mas subtotal <= 100 -> sem desconto
    public void ct12_CP4_vipAbaixoDoLimiteSemDesconto() {
        assertTrue(p.processar(new double[]{80.0}, "PIX", true, 1));
        assertEquals(80.0, p.getUltimoTotal(), DELTA);
    }

    @Test // CP5: precos == null -> NPE em precos.length -> catch vazio
    public void ct13_CP5_precosNuloEmObjetoNovoRetornaFalse() {
        assertFalse(p.processar(null, "PIX", false, 1));
        assertEquals(0.0, p.getUltimoTotal(), DELTA);
    }

    @Test // CP6: pagamento == null -> NPE dentro de calcularAcrescimo -> catch vazio
    public void ct14_CP6_pagamentoNuloEmObjetoNovoRetornaFalse() {
        assertFalse(p.processar(new double[]{150.0}, null, true, 1));
        assertEquals(0.0, p.getUltimoTotal(), DELTA);
    }

    /**
     * CP7: ramo falso de "total >= 0" — caminho INVIÁVEL.
     * Tenta as entradas mais extremas possíveis; em todas o ramo falso não é alcançado,
     * o que comprova que a condição é redundante (código morto).
     */
    @Test
    public void ct15_CP7_ramoTotalNegativoEInalcancavel() {
        double[][] extremos = {
            {-1.0}, {-Double.MAX_VALUE}, {Double.NEGATIVE_INFINITY}, {Double.NaN},
            {-0.0}, {Double.MAX_VALUE, Double.MAX_VALUE}, {Double.POSITIVE_INFINITY},
            {Double.MIN_VALUE}, {0.0}
        };
        String[] formas = {"PIX", "CREDITO", "OUTRA"};
        int[] parcelas = {Integer.MIN_VALUE, -1, 0, 1, 2, Integer.MAX_VALUE};
        for (double[] precos : extremos) {
            for (String forma : formas) {
                for (int n : parcelas) {
                    for (boolean vip : new boolean[]{true, false}) {
                        ProcessadorPedidos novo = new ProcessadorPedidos();
                        assertTrue("total >= 0 foi falso para alguma entrada",
                                novo.processar(precos, forma, vip, n));
                        assertTrue(novo.getUltimoTotal() >= 0);
                    }
                }
            }
        }
    }

    @Test // CP8: laço não executa e VIP verdadeiro -> testa "subtotal > 100" falso
    public void ct16_CP8_carrinhoVazioVip() {
        assertTrue(p.processar(new double[]{}, "PIX", true, 1));
        assertEquals(0.0, p.getUltimoTotal(), DELTA);
    }

    @Test // Limite VIP: exatamente 100 não ganha desconto; 100.01 ganha
    public void ct17_limiteVipCemExato() {
        assertTrue(p.processar(new double[]{100.0}, "PIX", true, 1));
        assertEquals(100.0, p.getUltimoTotal(), DELTA);
        assertTrue(p.processar(new double[]{100.01}, "PIX", true, 1));
        assertEquals(90.009, p.getUltimoTotal(), DELTA);
    }

    @Test // Interação entre os métodos: acréscimo calculado sobre o subtotal JÁ descontado
    public void ct18_interacaoVipComCreditoParcelado() {
        assertTrue(p.processar(new double[]{120.0, 80.0}, "CREDITO", true, 3));
        assertEquals(194.4, p.getUltimoTotal(), 1e-6); // 200*0.9 = 180; 180*0.08 = 14.4
    }

    /**
     * Aresta excepcional e15 com uma exceção que NÃO é NPE, induzida por um test double (stub):
     * uma subclasse anônima sobrescreve calcularAcrescimo() para lançar IllegalStateException,
     * simulando uma falha externa (ex.: serviço de taxas fora do ar) sem alterar o código original.
     */
    @Test
    public void ct19_e15_stubLancaExcecaoQualquerEhEngolida() {
        ProcessadorPedidos comFalha = new ProcessadorPedidos() {
            @Override
            public double calcularAcrescimo(String pagamento, double subtotal, int parcelas) {
                throw new IllegalStateException("serviço de taxas indisponível (simulado)");
            }
        };
        assertFalse(comFalha.processar(new double[]{150.0}, "PIX", true, 1));
        assertEquals(0.0, comFalha.getUltimoTotal(), DELTA);
    }

    // =====================================================================
    // Defeitos do legado — estes testes DEVEM FALHAR no original
    // =====================================================================

    @Test // Estado obsoleto: pedido inválido após um aprovado retorna true
    public void def01_pedidoInvalidoAposAprovadoDeveSerRecusado() {
        assertTrue(p.processar(new double[]{50.0}, "PIX", false, 1));
        assertFalse("precos nulo deveria ser recusado", p.processar(null, "PIX", false, 1));
    }

    @Test // Estado obsoleto: total do pedido anterior "vaza" para o pedido com erro
    public void def02_totalNaoDeveVazarDoPedidoAnterior() {
        p.processar(new double[]{50.0}, "PIX", false, 1);
        p.processar(new double[]{999.0}, null, false, 1);
        assertEquals("ultimoTotal deveria ser zerado após falha", 0.0, p.getUltimoTotal(), DELTA);
    }

    @Test
    public void def03_carrinhoVazioDeveSerRecusado() {
        assertFalse(p.processar(new double[]{}, "PIX", false, 1));
    }

    @Test
    public void def04_precoNegativoDeveRecusarPedido() {
        assertFalse(p.processar(new double[]{-5.0, 150.0}, "PIX", false, 1));
    }

    @Test
    public void def05_formaDePagamentoDesconhecidaDeveSerRecusada() {
        assertFalse(p.processar(new double[]{100.0}, "BOLETO", false, 1));
    }

    @Test
    public void def06_parcelasInvalidasDevemSerRecusadas() {
        assertFalse(p.processar(new double[]{100.0}, "CREDITO", false, 0));
    }

    @Test // double não representa 0,1 + 0,2 exatamente
    public void def07_precisaoMonetaria() {
        p.processar(new double[]{0.1, 0.2}, "PIX", false, 1);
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
}
