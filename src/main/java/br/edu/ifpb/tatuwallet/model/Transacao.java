package br.edu.ifpb.tatuwallet.model;

import br.edu.ifpb.tatuwallet.util.ValidadorEndereco;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public class Transacao {

    public enum Papel {
        ORIGEM, DESTINO, AMBOS, INDEFINIDO
    }

    private Long id;
    private Carteira carteiraOrigem;
    private String enderecoDestino;
    private BigDecimal valorEth;
    private String hash;
    private StatusTransacao status;
    private LocalDateTime dataHora;

    public Transacao() {
    }

    public Transacao(Long id, Carteira carteiraOrigem, String enderecoDestino, BigDecimal valorEth,
                     String hash, StatusTransacao status, LocalDateTime dataHora) {
        this.id = id;
        this.carteiraOrigem = carteiraOrigem;
        this.enderecoDestino = enderecoDestino;
        this.valorEth = valorEth;
        this.hash = hash;
        this.status = status;
        this.dataHora = dataHora;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Carteira getCarteiraOrigem() {
        return carteiraOrigem;
    }

    public void setCarteiraOrigem(Carteira carteiraOrigem) {
        this.carteiraOrigem = carteiraOrigem;
    }

    public String getEnderecoDestino() {
        return enderecoDestino;
    }

    public void setEnderecoDestino(String enderecoDestino) {
        this.enderecoDestino = enderecoDestino;
    }

    public BigDecimal getValorEth() {
        return valorEth;
    }

    public void setValorEth(BigDecimal valorEth) {
        this.valorEth = valorEth;
    }

    public String getHash() {
        return hash;
    }

    public void setHash(String hash) {
        this.hash = hash;
    }

    public StatusTransacao getStatus() {
        return status;
    }

    public void setStatus(StatusTransacao status) {
        this.status = status;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    /** Identifica o papel das carteiras incluídas na consulta do histórico. */
    public Papel identificarPapel(List<Carteira> carteirasConsultadas) {
        Long origemId = carteiraOrigem == null ? null : carteiraOrigem.getId();
        if (origemId == null) {
            return Papel.INDEFINIDO;
        }

        boolean destinoValido = enderecoDestino != null
                && ValidadorEndereco.ehValido(enderecoDestino.toLowerCase(Locale.ROOT));
        boolean origem = false;
        boolean destino = false;
        for (Carteira carteira : carteirasConsultadas) {
            if (carteira == null || carteira.getId() == null) {
                continue;
            }
            origem |= origemId.equals(carteira.getId());
            destino |= destinoValido && enderecoDestino.equalsIgnoreCase(carteira.getEndereco());
        }

        if (origem && destino) {
            return Papel.AMBOS;
        }
        if (origem) {
            return Papel.ORIGEM;
        }
        return destino ? Papel.DESTINO : Papel.INDEFINIDO;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Transacao transacao)) return false;
        return Objects.equals(id, transacao.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Transacao{" +
                "id=" + id +
                ", carteiraOrigem=" + carteiraOrigem +
                ", enderecoDestino='" + enderecoDestino + '\'' +
                ", valorEth=" + valorEth +
                ", hash='" + hash + '\'' +
                ", status=" + status +
                ", dataHora=" + dataHora +
                '}';
    }
}
