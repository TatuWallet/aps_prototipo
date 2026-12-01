package br.edu.ifpb.tatuwallet.model;

import java.util.Objects;

public class Criptomoeda {

    private Long id;
    private String simbolo;
    private String nome;

    public Criptomoeda() {
    }

    public Criptomoeda(Long id, String simbolo, String nome) {
        this.id = id;
        this.simbolo = simbolo;
        this.nome = nome;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSimbolo() {
        return simbolo;
    }

    public void setSimbolo(String simbolo) {
        this.simbolo = simbolo;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Criptomoeda that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Criptomoeda{" +
                "id=" + id +
                ", simbolo='" + simbolo + '\'' +
                ", nome='" + nome + '\'' +
                '}';
    }
}
