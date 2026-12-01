package br.edu.ifpb.tatuwallet.blockchain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;

import static org.junit.jupiter.api.Assertions.*;

class ConversorUnidadesTest {

    private static final BigInteger UM_ETH_EM_WEI = BigInteger.TEN.pow(18);

    @Test
    void deveConverterUmEthParaWeiEIdaEVolta() {
        BigInteger wei = ConversorUnidades.ethParaWei(BigDecimal.ONE);
        assertEquals(UM_ETH_EM_WEI, wei);

        BigDecimal eth = ConversorUnidades.weiParaEth(wei);
        assertEquals(18, eth.scale());
        assertEquals(0, BigDecimal.ONE.compareTo(eth));

        BigDecimal fracao = new BigDecimal("1.234567890123456789");
        BigInteger fracaoWei = ConversorUnidades.ethParaWei(fracao);
        assertEquals(0, fracao.compareTo(ConversorUnidades.weiParaEth(fracaoWei)));
    }

    @Test
    void deveConverterZeroNosDoisSentidos() {
        assertEquals(BigInteger.ZERO, ConversorUnidades.ethParaWei(BigDecimal.ZERO));
        BigDecimal ethZero = ConversorUnidades.weiParaEth(BigInteger.ZERO);
        assertEquals(18, ethZero.scale());
        assertEquals(0, BigDecimal.ZERO.compareTo(ethZero));
    }

    @Test
    void deveRejeitarMaisDeDezoitoCasasDecimais() {
        BigDecimal dezenoveCasas = new BigDecimal("0.0000000000000000001");
        assertThrows(IllegalArgumentException.class, () -> ConversorUnidades.ethParaWei(dezenoveCasas));
    }

    @Test
    void deveRejeitarValoresNegativos() {
        assertThrows(IllegalArgumentException.class, () -> ConversorUnidades.ethParaWei(new BigDecimal("-0.1")));
        assertThrows(IllegalArgumentException.class, () -> ConversorUnidades.weiParaEth(BigInteger.valueOf(-1)));
        assertThrows(IllegalArgumentException.class, () -> ConversorUnidades.bigIntegerParaHex(BigInteger.valueOf(-1)));
    }

    @Test
    void deveConverterHexParaBigIntegerEBigIntegerParaHex() {
        assertEquals(BigInteger.ZERO, ConversorUnidades.hexParaBigInteger("0x"));
        assertEquals(BigInteger.ZERO, ConversorUnidades.hexParaBigInteger("0x0"));
        assertEquals(UM_ETH_EM_WEI, ConversorUnidades.hexParaBigInteger("0xde0b6b3a7640000"));

        assertEquals("0x0", ConversorUnidades.bigIntegerParaHex(BigInteger.ZERO));
        assertEquals("0xde0b6b3a7640000", ConversorUnidades.bigIntegerParaHex(UM_ETH_EM_WEI));
    }
}
