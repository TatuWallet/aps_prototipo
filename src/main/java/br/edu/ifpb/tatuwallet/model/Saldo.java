package br.edu.ifpb.tatuwallet.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

public class Saldo {

    private Long id;
    private Carteira carteira;
    private Criptomoeda ativo;
    private BigDecimal valorEth;
    private LocalDateTime dataHora;

    public Saldo() {
    }

    public Saldo(Long id, Carteira carteira, Criptomoeda ativo, BigDecimal valorEth, LocalDateTime dataHora) {
        this.id = id;
        this.carteira = carteira;
        this.ativo = ativo;
        this.valorEth = valorEth;
        this.dataHora = dataHora;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Carteira getCarteira() {
        return carteira;
    }

    public void setCarteira(Carteira carteira) {
        this.carteira = carteira;
    }

    public Criptomoeda getAtivo() {
        return ativo;
    }

    public void setAtivo(Criptomoeda ativo) {
        this.ativo = ativo;
    }

    public BigDecimal getValorEth() {
        return valorEth;
    }

    public void setValorEth(BigDecimal valorEth) {
        this.valorEth = valorEth;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public void setDataHora(LocalDateTime dataHora) {
        this.dataHora = dataHora;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Saldo saldo)) return false;
        return Objects.equals(id, saldo.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Saldo{" +
                "id=" + id +
                ", carteira=" + carteira +
                ", ativo=" + ativo +
                ", valorEth=" + valorEth +
                ", dataHora=" + dataHora +
                '}';
    }
}
