# Sistema de Loja Virtual

Projeto da terceira unidade para a disciplina de Gerência de 
Configuração e Mudanças (DIM-0517). Sem front-end: 
tudo é executado pelo terminal.

## Arquitetura
| Camada | Pacote | Responsabilidade |
|---|---|---|
| Serviço | `br.ufrn.loja.service` | Regras de negócio (`LojaService`), independente da API |
| API REST | `br.ufrn.loja.api` | Traduz HTTP ↔ serviço, sem regras de negócio |

`br.ufrn.loja.util.Json` é um leitor/escritor JSON mínimo (sem dependências externas).

## Requisitos
JDK 17+ e Maven 3.8+.

## Executar
```bash
mvn package
java -jar target/loja-virtual-1.0.0.jar [porta]   # padrão 8080
```

## Usar pelo terminal (curl)
```bash
# Cadastrar produto
curl -i -X POST localhost:8080/loja/produto -H "Content-Type: application/json" \
     -d '{"codigo":123,"preco":59.90}'

# Cadastrar produto com categoria opcional
curl -i -X POST localhost:8080/loja/produto -H "Content-Type: application/json" \
     -d '{"codigo":456,"preco":39.90,"tipo":"DESTAQUE"}'

# Cadastrar produto com estoque inicial opcional (padrão 0)
curl -i -X POST localhost:8080/loja/produto -H "Content-Type: application/json" \
     -d '{"codigo":321,"preco":59.90,"tipo":"NORMAL","estoque":20}'

# Testar a pontuação: Destaque começa com 10 e venda de 54 unidades deve resultar em 15
curl.exe -i -X POST http://localhost:8080/loja/produto -H "Content-Type: application/json" -d '{"codigo":789,"preco":10.00,"tipo":"DESTAQUE"}'
curl.exe -i -X PUT http://localhost:8080/loja/produto/789/entrada -H "Content-Type: application/json" -d '{"quantidade":54}'
curl.exe -i -X POST http://localhost:8080/loja/venda -H "Content-Type: application/json" -d '{"itens":[{"codigo":789,"quantidade":54}]}'
# A resposta da venda deve conter "pontuacaoPopularidade":15

# Consultar estoque
curl -i localhost:8080/loja/produto/123/estoque

# Entrada de estoque (reposição)
curl -i -X PUT localhost:8080/loja/produto/123/entrada -H "Content-Type: application/json" \
     -d '{"quantidade":10}'

# Saída de estoque (perda, avaria ou ajuste)
curl -i -X PUT localhost:8080/loja/produto/123/saida -H "Content-Type: application/json" \
     -d '{"quantidade":5}'

# Venda
curl -i -X POST localhost:8080/loja/venda -H "Content-Type: application/json" \
     -d '{"itens":[{"codigo":123,"quantidade":2},{"codigo":456,"quantidade":1}]}'

# Reajustar todos os produtos importados em 10,5%
curl -i -X PUT localhost:8080/loja/produto/reajuste -H "Content-Type: application/json" \
     -d '{"taxa":10.5}'
```

## Endpoints
| Operação | Requisição | Resposta |
|---|---|---|
| Cadastrar Produto | `POST /loja/produto` `{"codigo":123,"preco":59.90,"tipo":"DESTAQUE","estoque":20}` (`tipo` opcional: `NORMAL`, `DESTAQUE` ou `IMPORTADO`; padrão `NORMAL`; `estoque` opcional: quantidade inicial, padrão `0`) | `201` `{"codigo":123,"preco":59.90,"estoque":20,"tipo":"DESTAQUE","pontuacaoPopularidade":10}`; `409` se já existe; `400` se o tipo for inválido ou o estoque inicial for negativo |
| Reajustar importados | `PUT /loja/produto/reajuste` `{"taxa":10.5}` | `200` `{"produtos":[{"codigo":456,"preco":221.00}]}`; lista apenas produtos importados; `400` se a taxa estiver ausente, inválida ou negativa |
| Consultar Estoque | `GET /loja/produto/{codigo}/estoque` | `200` `{"codigo":123,"estoque":0}`; `404` se não existe |
| Entrada de Estoque | `PUT /loja/produto/{codigo}/entrada` `{"quantidade":10}` | `200` `{"codigo":123,"estoque":10}`; `404` se não existe; `400` |
| Saída de Estoque | `PUT /loja/produto/{codigo}/saida` `{"quantidade":5}` | `200` `{"codigo":123,"estoque":5}`; `404` se não existe; `409` se o estoque é insuficiente; `400` |
| Venda | `POST /loja/venda` `{"itens":[{"codigo":123,"quantidade":2},{"codigo":456,"quantidade":1}]}` | `201`; inclui a pontuação de popularidade apenas nos itens de produtos `DESTAQUE`; `404` se algum produto não existe; `409` se o estoque de algum produto é insuficiente; `400` |

`400`: campo ausente ou com tipo inválido (ex.: `"abc"`, `2.5` em `codigo`, `quantidade` ou `estoque`), preço negativo, estoque inicial negativo, quantidade menor ou igual a zero, ou lista de itens ausente ou vazia. Em caso de erro, nenhum estoque é alterado.

`409` por estoque insuficiente: a saída de estoque e a venda não podem deixar o estoque de nenhum produto negativo. A resposta é `{"erro":"Estoque insuficiente para o produto 123"}` e nenhum estoque é alterado.

A venda é atômica: todos os itens são validados antes de qualquer baixa. Se algum item for inválido, o estoque de nenhum produto é alterado.

Produtos `DESTAQUE` começam com 10 pontos de popularidade e recebem um ponto para cada 10 unidades vendidas em uma venda (por exemplo, 54 unidades rendem 5 pontos). As frações não são acumuladas entre vendas. A pontuação só é retornada para produtos `DESTAQUE`.

O reajuste aplica a taxa percentual ao preço atual de cada produto `IMPORTADO`; os novos preços são arredondados para duas casas decimais (`HALF_UP`). A taxa deve ser maior ou igual a zero.

## Testes unitários

Execute com `mvn test`.

## Integração contínua (GitHub Actions)
| Workflow | Arquivo | Gatilho | O que faz |
|---|---|---|---|
| Workflow 01 | `.github/workflows/workflow01.yml` | push em `feature/**` | Resolve as dependências e compila, sem rodar os testes |
| Workflow 02 | `.github/workflows/workflow02.yml` | PR para `develop` (abertura e novos commits) | Resolve as dependências, compila e executa os testes unitários sobre o merge com a `develop` |
| Workflow 03 | `.github/workflows/workflow03.yml` | PR de `feature/*` aceito na `develop` | Cria ou atualiza a tag `build-<branch sem feature/>` no commit de merge |

A `develop` é protegida: o merge de um PR só é liberado depois que o Workflow 02 termina com sucesso.

## Uso direto da camada de serviço
```java
LojaService s = new LojaService();
s.cadastrarProduto(123, new BigDecimal("59.90"), CategoriaProduto.DESTAQUE);
s.cadastrarProduto(456, new BigDecimal("10.00"), CategoriaProduto.NORMAL, 20);
int estoque = s.consultarEstoque(123);
s.entradaEstoque(123, 10);
s.saidaEstoque(123, 5);
Venda venda = s.realizarVenda(List.of(new ItemVenda(123, 2)));
```