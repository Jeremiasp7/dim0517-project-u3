package br.ufrn.loja.service;

import java.math.BigDecimal;


public class Produto {
    private final int codigo;
    private BigDecimal preco;
    private int estoque;
    private final CategoriaProduto categoria;

    public Produto(int codigo, BigDecimal preco, CategoriaProduto categoria) {
        this.codigo = codigo;
        this.preco = preco;
        this.categoria = categoria == null ? CategoriaProduto.NORMAL : categoria;
        this.estoque = 0;
    }

    public int getCodigo() { return codigo; }
    public BigDecimal getPreco() { return preco; }
    public int getEstoque() { return estoque; }
    public CategoriaProduto getCategoria() { return categoria; }
    public int getPontuacaoPopularidade() { return 0; }

    protected final void atualizarPreco(BigDecimal novoPreco) {
        this.preco = novoPreco;
    }

    void adicionarEstoque(int quantidade) {
        this.estoque += quantidade;
    }

    void removerEstoque(int quantidade) {
        this.estoque -= quantidade;
    }

    void validarVenda(long quantidadeVendida) { }

    void registrarVenda(long quantidadeVendida) { }
}
