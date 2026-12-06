package br.ufrn.loja.service;

import java.math.BigDecimal;

public class ProdutoDestaque extends Produto {
    private int pontuacaoPopularidade;

    public ProdutoDestaque(int codigo, BigDecimal preco) {
        super(codigo, preco, CategoriaProduto.DESTAQUE);
        this.pontuacaoPopularidade = 10;
    }

    @Override
    public int getPontuacaoPopularidade() {
        return pontuacaoPopularidade;
    }

    @Override
    void validarVenda(long quantidadeVendida) {
        long pontos = quantidadeVendida / 10;
        if (pontos > Integer.MAX_VALUE - (long) pontuacaoPopularidade) {
            throw new DadosInvalidosException("A pontuação de popularidade excederia o limite permitido");
        }
    }

    @Override
    void registrarVenda(long quantidadeVendida) {
        pontuacaoPopularidade += (int) (quantidadeVendida / 10);
    }
}
