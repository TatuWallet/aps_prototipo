package br.edu.ifpb.tatuwallet.model;

import java.util.Objects;

public class Favorito {

    private Long id;
    private Usuario usuario;
    private Criptomoeda criptomoeda;

    public Favorito() {
    }

    public Favorito(Long id, Usuario usuario, Criptomoeda criptomoeda) {
        this.id = id;
        this.usuario = usuario;
        this.criptomoeda = criptomoeda;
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

    public Criptomoeda getCriptomoeda() {
        return criptomoeda;
    }

    public void setCriptomoeda(Criptomoeda criptomoeda) {
        this.criptomoeda = criptomoeda;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Favorito favorito)) return false;
        return Objects.equals(id, favorito.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Favorito{" +
                "id=" + id +
                ", usuario=" + usuario +
                ", criptomoeda=" + criptomoeda +
                '}';
    }
}
