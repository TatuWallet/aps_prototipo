package br.edu.ifpb.tatuwallet.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

public class PrecoHistorico {

    private Long id;
    private Criptomoeda criptomoeda;
    private BigDecimal preco;
    private LocalDateTime dataHora;

    public PrecoHistorico() {
    }

    public PrecoHistorico(Long id, Criptomoeda criptomoeda, BigDecimal preco, LocalDateTime dataHora) {
        this.id = id;
        this.criptomoeda = criptomoeda;
        this.preco = preco;
        this.dataHora = dataHora;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Criptomoeda getCriptomoeda() {
        return criptomoeda;
    }

    public void setCriptomoeda(Criptomoeda criptomoeda) {
        this.criptomoeda = criptomoeda;
    }

    public BigDecimal getPreco() {
        return preco;
    }

    public void setPreco(BigDecimal preco) {
        this.preco = preco;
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
        if (!(o instanceof PrecoHistorico that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "PrecoHistorico{" +
                "id=" + id +
                ", criptomoeda=" + criptomoeda +
                ", preco=" + preco +
                ", dataHora=" + dataHora +
                '}';
    }
}
