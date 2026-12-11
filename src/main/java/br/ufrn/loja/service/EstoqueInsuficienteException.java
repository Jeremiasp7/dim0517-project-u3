package br.ufrn.loja.service;


public class EstoqueInsuficienteException extends RuntimeException {
    public EstoqueInsuficienteException(int codigo) {
        super("Estoque insuficiente para o produto " + codigo);
    }
}
