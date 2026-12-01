package br.edu.ifpb.tatuwallet.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

public class MovimentacaoFiat {

    private Long id;
    private Usuario usuario;
    private BigDecimal valor;
    private NaturezaMovimentacao natureza;
    private LocalDateTime dataHora;

    public MovimentacaoFiat() {
    }

    public MovimentacaoFiat(Long id, Usuario usuario, BigDecimal valor,
                            NaturezaMovimentacao natureza, LocalDateTime dataHora) {
        this.id = id;
        this.usuario = usuario;
        this.valor = valor;
        this.natureza = natureza;
        this.dataHora = dataHora;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    public BigDecimal getValor() {
        return valor;
    }

    public void setValor(BigDecimal valor) {
        this.valor = valor;
    }

    public NaturezaMovimentacao getNatureza() {
        return natureza;
    }

    public void setNatureza(NaturezaMovimentacao natureza) {
        this.natureza = natureza;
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
        if (!(o instanceof MovimentacaoFiat that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "MovimentacaoFiat{" +
                "id=" + id +
                ", usuario=" + usuario +
                ", valor=" + valor +
                ", natureza=" + natureza +
                ", dataHora=" + dataHora +
                '}';
    }
}
