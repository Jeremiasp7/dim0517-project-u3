package br.ufrn.loja.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class ProdutoImportado extends Produto {
    public ProdutoImportado(int codigo, BigDecimal preco) {
        super(codigo, preco, CategoriaProduto.IMPORTADO);
    }

    public void reajustarPreco(BigDecimal taxaPercentual) {
        if (taxaPercentual == null || taxaPercentual.signum() < 0) {
            throw new DadosInvalidosException("A taxa deve ser maior ou igual a zero");
        }

        BigDecimal fator = BigDecimal.ONE.add(taxaPercentual.movePointLeft(2));
        BigDecimal novoPreco = getPreco().multiply(fator).setScale(2, RoundingMode.HALF_UP);
        atualizarPreco(novoPreco);
    }
}
