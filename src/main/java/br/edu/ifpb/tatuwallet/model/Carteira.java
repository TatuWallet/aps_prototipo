package br.edu.ifpb.tatuwallet.model;

import java.util.Objects;

public class Carteira {

    private Long id;
    private String endereco;
    private TipoCarteira tipo;
    private String apelido;
    private Usuario usuario;

    public Carteira() {
    }

    public Carteira(Long id, String endereco, TipoCarteira tipo, String apelido, Usuario usuario) {
        this.id = id;
        this.endereco = endereco;
        this.tipo = tipo;
        this.apelido = apelido;
        this.usuario = usuario;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getEndereco() {
        return endereco;
    }

    public void setEndereco(String endereco) {
        this.endereco = endereco;
    }

    public TipoCarteira getTipo() {
        return tipo;
    }

    public void setTipo(TipoCarteira tipo) {
        this.tipo = tipo;
    }

    public String getApelido() {
        return apelido;
    }

    public void setApelido(String apelido) {
        this.apelido = apelido;
    }

    public Usuario getUsuario() {
        return usuario;
    }

    public void setUsuario(Usuario usuario) {
        this.usuario = usuario;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Carteira carteira)) return false;
        return Objects.equals(id, carteira.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Carteira{" +
                "id=" + id +
                ", endereco='" + endereco + '\'' +
                ", tipo=" + tipo +
                ", apelido='" + apelido + '\'' +
                ", usuario=" + usuario +
                '}';
    }
}
