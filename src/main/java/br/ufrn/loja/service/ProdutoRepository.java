package br.ufrn.loja.service;

import java.util.List;
import java.util.Optional;


public interface ProdutoRepository {
    Optional<Produto> buscarPorCodigo(int codigo);
    List<Produto> listarTodos();
    void salvar(Produto produto);
}
