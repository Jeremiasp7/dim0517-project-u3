package br.ufrn.loja.service;

import br.ufrn.loja.api.LojaController;
import com.sun.net.httpserver.HttpServer;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LojaServiceTest {
    private final LojaService loja = new LojaService();

    @Test
    void cadastraProdutoComCodigoPrecoEEstoqueZero() {
        BigDecimal preco = new BigDecimal("59.90");

        Produto produto = loja.cadastrarProduto(123, preco, CategoriaProduto.NORMAL);

        assertEquals(123, produto.getCodigo());
        assertEquals(preco, produto.getPreco());
        assertEquals(0, produto.getEstoque());
        assertEquals(CategoriaProduto.NORMAL, produto.getCategoria());
        assertEquals(0, loja.consultarEstoque(123));
    }

    @Test
    void cadastraProdutoComCategoriaInformada() {
        Produto destaque = loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.DESTAQUE);
        Produto importado = loja.cadastrarProduto(456, BigDecimal.ONE, CategoriaProduto.IMPORTADO);

        assertEquals(CategoriaProduto.DESTAQUE, destaque.getCategoria());
        assertEquals(CategoriaProduto.IMPORTADO, importado.getCategoria());
        assertInstanceOf(ProdutoDestaque.class, destaque);
        assertInstanceOf(ProdutoImportado.class, importado);
        assertEquals(10, destaque.getPontuacaoPopularidade());
        assertEquals(0, importado.getPontuacaoPopularidade());
    }

    @Test
    void categoriaAusenteUsaNormal() {
        Produto produto = loja.cadastrarProduto(123, BigDecimal.ONE);

        assertEquals(CategoriaProduto.NORMAL, produto.getCategoria());
        assertEquals(0, produto.getPontuacaoPopularidade());
    }

    @Test
    void vendaDeDestaqueAcrescentaUmPontoPorDezUnidadesVendidas() {
        Produto produto = loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.DESTAQUE);
        loja.entradaEstoque(123, 54);

        Venda venda = loja.realizarVenda(List.of(new ItemVenda(123, 54)));

        assertEquals(15, produto.getPontuacaoPopularidade());
        assertEquals(15, venda.itens().get(0).pontuacaoPopularidade());
    }

    @Test
    void fracoesDeUnidadesVendidasNaoSaoAcumuladasEntreVendas() {
        Produto produto = loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.DESTAQUE);
        loja.entradaEstoque(123, 18);

        loja.realizarVenda(List.of(new ItemVenda(123, 9)));
        loja.realizarVenda(List.of(new ItemVenda(123, 9)));

        assertEquals(10, produto.getPontuacaoPopularidade());
    }

    @Test
    void unidadesDeLinhasRepetidasSaoSomadasParaPontuacaoNaMesmaVenda() {
        Produto produto = loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.DESTAQUE);
        loja.entradaEstoque(123, 10);

        loja.realizarVenda(List.of(new ItemVenda(123, 5), new ItemVenda(123, 5)));

        assertEquals(11, produto.getPontuacaoPopularidade());
    }

    @Test
    void produtoNaoDestaqueNaoGanhaPontosEmUmaVenda() {
        Produto produto = loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 20);

        loja.realizarVenda(List.of(new ItemVenda(123, 20)));

        assertEquals(0, produto.getPontuacaoPopularidade());
    }

    @Test
    void reajustaSomenteProdutosImportadosComTaxaPercentual() {
        ProdutoImportado primeiro = (ProdutoImportado)
                loja.cadastrarProduto(123, new BigDecimal("200.00"), CategoriaProduto.IMPORTADO);
        ProdutoImportado segundo = (ProdutoImportado)
                loja.cadastrarProduto(456, new BigDecimal("50.00"), CategoriaProduto.IMPORTADO);
        Produto normal = loja.cadastrarProduto(789, new BigDecimal("100.00"), CategoriaProduto.NORMAL);
        Produto destaque = loja.cadastrarProduto(987, new BigDecimal("80.00"), CategoriaProduto.DESTAQUE);

        List<ProdutoImportado> reajustados = loja.reajustarPrecosImportados(new BigDecimal("10.5"));

        assertEquals(List.of(123, 456),
                reajustados.stream().map(ProdutoImportado::getCodigo).toList());
        assertEquals(new BigDecimal("221.00"), primeiro.getPreco());
        assertEquals(new BigDecimal("55.25"), segundo.getPreco());
        assertEquals(new BigDecimal("100.00"), normal.getPreco());
        assertEquals(new BigDecimal("80.00"), destaque.getPreco());
    }

    @Test
    void reajusteSemProdutosImportadosRetornaListaVazia() {
        loja.cadastrarProduto(123, new BigDecimal("100.00"), CategoriaProduto.NORMAL);

        assertEquals(List.of(), loja.reajustarPrecosImportados(new BigDecimal("10.5")));
    }

    @Test
    void rejeitaTaxaDeReajusteNegativaSemAlterarPrecos() {
        ProdutoImportado importado = (ProdutoImportado)
                loja.cadastrarProduto(123, new BigDecimal("200.00"), CategoriaProduto.IMPORTADO);

        assertThrows(DadosInvalidosException.class,
                () -> loja.reajustarPrecosImportados(new BigDecimal("-1")));

        assertEquals(new BigDecimal("200.00"), importado.getPreco());
    }

    @Test
    void rejeitaCadastroComCodigoDuplicado() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 5);

        assertThrows(ProdutoJaExisteException.class,
                () -> loja.cadastrarProduto(123, BigDecimal.TEN, CategoriaProduto.NORMAL));

        assertEquals(5, loja.consultarEstoque(123));
    }

    @Test
    void consultaEstoqueDoProdutoInformado() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.cadastrarProduto(456, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 8);
        loja.entradaEstoque(456, 3);

        assertEquals(8, loja.consultarEstoque(123));
        assertEquals(3, loja.consultarEstoque(456));
    }

    @Test
    void rejeitaConsultaDeProdutoInexistente() {
        assertThrows(ProdutoNaoEncontradoException.class, () -> loja.consultarEstoque(123));
    }

    @Test
    void somaEntradaAoEstoqueExistente() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 4);

        Produto produto = loja.entradaEstoque(123, 6);

        assertEquals(10, produto.getEstoque());
        assertEquals(10, loja.consultarEstoque(123));
    }

    @Test
    void rejeitaEntradaDeProdutoInexistente() {
        assertThrows(ProdutoNaoEncontradoException.class, () -> loja.entradaEstoque(123, 4));
    }

    @Test
    void subtraiSaidaDoEstoqueExistente() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 10);

        Produto produto = loja.saidaEstoque(123, 4);

        assertEquals(6, produto.getEstoque());
        assertEquals(6, loja.consultarEstoque(123));
    }

    @Test
    void rejeitaSaidaDeProdutoInexistente() {
        assertThrows(ProdutoNaoEncontradoException.class, () -> loja.saidaEstoque(123, 4));
    }

    @Test
    void rejeitaSaidaMaiorQueEstoqueEPreservaSaldo() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 3);

        EstoqueInsuficienteException erro = assertThrows(EstoqueInsuficienteException.class,
                () -> loja.saidaEstoque(123, 5));

        assertEquals("Estoque insuficiente para o produto 123", erro.getMessage());
        assertEquals(3, loja.consultarEstoque(123));
    }

    @Test
    void permiteSaidaIgualAoEstoqueEZeraSaldo() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 3);

        Produto produto = loja.saidaEstoque(123, 3);

        assertEquals(0, produto.getEstoque());
        assertEquals(0, loja.consultarEstoque(123));
    }

    @Test
    void rejeitaSaidaDeProdutoSemEstoque() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);

        assertThrows(EstoqueInsuficienteException.class, () -> loja.saidaEstoque(123, 1));

        assertEquals(0, loja.consultarEstoque(123));
    }

    @Test
    void baixaEstoqueDeTodosOsItensDaVendaECalculaTotal() {
        loja.cadastrarProduto(123, new BigDecimal("59.90"), CategoriaProduto.NORMAL);
        loja.cadastrarProduto(456, new BigDecimal("12.35"), CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 10);
        loja.entradaEstoque(456, 7);

        Venda venda = loja.realizarVenda(List.of(new ItemVenda(123, 2), new ItemVenda(456, 3)));

        assertEquals(new BigDecimal("156.85"), venda.total());
        assertEquals(8, loja.consultarEstoque(123));
        assertEquals(4, loja.consultarEstoque(456));
    }

    @Test
    void vendaComProdutoInexistentePreservaEstoqueDeTodosOsItens() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.cadastrarProduto(456, BigDecimal.TEN, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 10);
        loja.entradaEstoque(456, 7);

        List<ItemVenda> itens = List.of(
                new ItemVenda(123, 2), new ItemVenda(456, 3), new ItemVenda(789, 1));

        assertThrows(ProdutoNaoEncontradoException.class, () -> loja.realizarVenda(itens));

        assertEquals(10, loja.consultarEstoque(123));
        assertEquals(7, loja.consultarEstoque(456));
    }

    @Test
    void rejeitaVendaMaiorQueEstoqueEPreservaEstoqueDeTodosOsItens() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.cadastrarProduto(456, BigDecimal.TEN, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 10);
        loja.entradaEstoque(456, 2);

        List<ItemVenda> itens = List.of(new ItemVenda(123, 4), new ItemVenda(456, 3));

        EstoqueInsuficienteException erro = assertThrows(EstoqueInsuficienteException.class,
                () -> loja.realizarVenda(itens));

        assertEquals("Estoque insuficiente para o produto 456", erro.getMessage());
        assertEquals(10, loja.consultarEstoque(123));
        assertEquals(2, loja.consultarEstoque(456));
    }

    @Test
    void rejeitaVendaQuandoItensRepetidosSomamMaisQueEstoque() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 5);

        List<ItemVenda> itens = List.of(new ItemVenda(123, 3), new ItemVenda(123, 3));

        assertThrows(EstoqueInsuficienteException.class, () -> loja.realizarVenda(itens));

        assertEquals(5, loja.consultarEstoque(123));
    }

    @Test
    void rejeitaVendaComProdutoRepetidoAcimaDoEstoqueEPreservaEstoqueDeTodosOsItens() {
        loja.cadastrarProduto(123, new BigDecimal("59.90"), CategoriaProduto.NORMAL);
        loja.cadastrarProduto(456, BigDecimal.TEN, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 8);
        loja.entradaEstoque(456, 3);

        List<ItemVenda> itens = List.of(
                new ItemVenda(123, 5), new ItemVenda(456, 1), new ItemVenda(123, 5));

        EstoqueInsuficienteException erro =
                assertThrows(EstoqueInsuficienteException.class, () -> loja.realizarVenda(itens));

        assertEquals("Estoque insuficiente para o produto 123", erro.getMessage());
        assertEquals(8, loja.consultarEstoque(123));
        assertEquals(3, loja.consultarEstoque(456));
    }

    @Test
    void permiteVendaQuandoItensRepetidosSomamExatamenteOEstoque() {
        loja.cadastrarProduto(123, new BigDecimal("2.50"), CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 8);

        Venda venda = loja.realizarVenda(List.of(new ItemVenda(123, 5), new ItemVenda(123, 3)));

        assertEquals(new BigDecimal("20.00"), venda.total());
        assertEquals(0, loja.consultarEstoque(123));
    }

    @Test
    void permiteVendaIgualAoEstoqueEZeraSaldo() {
        loja.cadastrarProduto(123, new BigDecimal("2.50"), CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 4);

        Venda venda = loja.realizarVenda(List.of(new ItemVenda(123, 4)));

        assertEquals(new BigDecimal("10.00"), venda.total());
        assertEquals(0, loja.consultarEstoque(123));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "-1", "-59.90"})
    void rejeitaCadastroComPrecoNegativoSemCriarProduto(String preco) {
        assertThrows(DadosInvalidosException.class,
                () -> loja.cadastrarProduto(123, new BigDecimal(preco), CategoriaProduto.NORMAL));

        assertThrows(ProdutoNaoEncontradoException.class, () -> loja.consultarEstoque(123));
    }

    @Test
    void rejeitaCadastroSemPrecoSemCriarProduto() {
        assertThrows(DadosInvalidosException.class, () -> loja.cadastrarProduto(123, null, CategoriaProduto.NORMAL));

        assertThrows(ProdutoNaoEncontradoException.class, () -> loja.consultarEstoque(123));
    }

    @Test
    void permiteCadastroComPrecoZero() {
        Produto produto = loja.cadastrarProduto(123, BigDecimal.ZERO, CategoriaProduto.NORMAL);

        assertEquals(BigDecimal.ZERO, produto.getPreco());
        assertEquals(0, loja.consultarEstoque(123));
    }

    @ParameterizedTest
    @EnumSource(CategoriaProduto.class)
    void cadastraProdutoComEstoqueInicialInformado(CategoriaProduto categoria) {
        Produto produto = loja.cadastrarProduto(123, new BigDecimal("59.90"), categoria, 20);

        assertEquals(20, produto.getEstoque());
        assertEquals(categoria, produto.getCategoria());
        assertEquals(20, loja.consultarEstoque(123));
    }

    @Test
    void permiteCadastroComEstoqueInicialZero() {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL, 0);

        assertEquals(0, loja.consultarEstoque(123));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, -20})
    void rejeitaCadastroComEstoqueInicialNegativoSemCriarProduto(int estoqueInicial) {
        assertThrows(DadosInvalidosException.class,
                () -> loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL, estoqueInicial));

        assertThrows(ProdutoNaoEncontradoException.class, () -> loja.consultarEstoque(123));
    }

    @Test
    void produtoComEstoqueInicialPodeSerVendidoSemEntrada() {
        loja.cadastrarProduto(123, new BigDecimal("10.00"), CategoriaProduto.NORMAL, 5);

        Venda venda = loja.realizarVenda(List.of(new ItemVenda(123, 3)));

        assertEquals(new BigDecimal("30.00"), venda.total());
        assertEquals(2, loja.consultarEstoque(123));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10})
    void rejeitaEntradaComQuantidadeNaoPositivaEPreservaEstoque(int quantidade) {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 5);

        assertThrows(DadosInvalidosException.class, () -> loja.entradaEstoque(123, quantidade));

        assertEquals(5, loja.consultarEstoque(123));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10})
    void rejeitaSaidaComQuantidadeNaoPositivaEPreservaEstoque(int quantidade) {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 5);

        assertThrows(DadosInvalidosException.class, () -> loja.saidaEstoque(123, quantidade));

        assertEquals(5, loja.consultarEstoque(123));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, -10})
    void rejeitaVendaComQuantidadeNaoPositivaEPreservaEstoqueDeTodosOsItens(int quantidade) {
        loja.cadastrarProduto(123, BigDecimal.ONE, CategoriaProduto.NORMAL);
        loja.cadastrarProduto(456, BigDecimal.TEN, CategoriaProduto.NORMAL);
        loja.entradaEstoque(123, 10);
        loja.entradaEstoque(456, 7);

        List<ItemVenda> itens = List.of(new ItemVenda(123, 2), new ItemVenda(456, quantidade));

        assertThrows(DadosInvalidosException.class, () -> loja.realizarVenda(itens));

        assertEquals(10, loja.consultarEstoque(123));
        assertEquals(7, loja.consultarEstoque(456));
    }

    @Test
    void endpointDeReajusteRetornaProdutosImportadosComPrecosAtualizados() throws Exception {
        LojaService service = new LojaService();
        service.cadastrarProduto(123, new BigDecimal("200.00"), CategoriaProduto.IMPORTADO);
        service.cadastrarProduto(456, new BigDecimal("100.00"), CategoriaProduto.NORMAL);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/loja", new LojaController(service));
        server.start();

        try {
            URI uri = URI.create("http://127.0.0.1:" + server.getAddress().getPort()
                    + "/loja/produto/reajuste");
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .header("Content-Type", "application/json")
                    .PUT(HttpRequest.BodyPublishers.ofString("{\"taxa\":10.5}"))
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString());

            assertEquals(200, response.statusCode());
            assertEquals("{\"produtos\":[{\"codigo\":123,\"preco\":221.00}]}",
                    response.body());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void respostasDaApiIncluemPontuacaoSomenteParaDestaques() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/loja", new LojaController(new LojaService()));
        server.start();

        try {
            URI baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            HttpClient client = HttpClient.newHttpClient();
            URI produtoUri = baseUri.resolve("/loja/produto");
            URI entradaNormalUri = baseUri.resolve("/loja/produto/301/entrada");
            URI entradaDestaqueUri = baseUri.resolve("/loja/produto/302/entrada");
            URI entradaImportadoUri = baseUri.resolve("/loja/produto/303/entrada");
            URI vendaUri = baseUri.resolve("/loja/venda");

            HttpResponse<String> normal = enviar(client, produtoUri, "POST",
                    "{\"codigo\":301,\"preco\":1}");
            HttpResponse<String> destaque = enviar(client, produtoUri, "POST",
                    "{\"codigo\":302,\"preco\":1,\"tipo\":\"DESTAQUE\"}");
            HttpResponse<String> importado = enviar(client, produtoUri, "POST",
                    "{\"codigo\":303,\"preco\":1,\"tipo\":\"IMPORTADO\"}");
            enviar(client, entradaNormalUri, "PUT", "{\"quantidade\":10}");
            enviar(client, entradaDestaqueUri, "PUT", "{\"quantidade\":10}");
            enviar(client, entradaImportadoUri, "PUT", "{\"quantidade\":10}");
            HttpResponse<String> venda = enviar(client, vendaUri, "POST",
                    "{\"itens\":[{\"codigo\":301,\"quantidade\":10},"
                            + "{\"codigo\":302,\"quantidade\":10},"
                            + "{\"codigo\":303,\"quantidade\":10}]}");

            assertEquals(201, normal.statusCode());
            assertFalse(normal.body().contains("pontuacaoPopularidade"));
            assertEquals(201, destaque.statusCode());
            assertTrue(destaque.body().contains("\"pontuacaoPopularidade\":10"));
            assertEquals(201, importado.statusCode());
            assertFalse(importado.body().contains("pontuacaoPopularidade"));
            assertEquals(201, venda.statusCode());
            assertEquals("{\"total\":30,\"itens\":["
                            + "{\"codigo\":301,\"quantidade\":10,\"subtotal\":10,\"estoque\":0},"
                            + "{\"codigo\":302,\"quantidade\":10,\"subtotal\":10,\"estoque\":0,"
                            + "\"pontuacaoPopularidade\":11},"
                            + "{\"codigo\":303,\"quantidade\":10,\"subtotal\":10,\"estoque\":0}]}",
                    venda.body());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void cadastroPelaApiAceitaEstoqueInicialOpcional() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/loja", new LojaController(new LojaService()));
        server.start();

        try {
            URI baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            HttpClient client = HttpClient.newHttpClient();
            URI produtoUri = baseUri.resolve("/loja/produto");

            HttpResponse<String> comEstoque = enviar(client, produtoUri, "POST",
                    "{\"codigo\":123,\"preco\":59.90,\"tipo\":\"NORMAL\",\"estoque\":20}");
            HttpResponse<String> semEstoque = enviar(client, produtoUri, "POST",
                    "{\"codigo\":456,\"preco\":10}");
            HttpResponse<String> consulta = enviar(client, baseUri.resolve("/loja/produto/123/estoque"), "GET", "");

            assertEquals(201, comEstoque.statusCode());
            assertEquals("{\"codigo\":123,\"preco\":59.90,\"estoque\":20,\"tipo\":\"NORMAL\"}",
                    comEstoque.body());
            assertEquals(201, semEstoque.statusCode());
            assertEquals("{\"codigo\":456,\"preco\":10,\"estoque\":0,\"tipo\":\"NORMAL\"}",
                    semEstoque.body());
            assertEquals(200, consulta.statusCode());
            assertEquals("{\"codigo\":123,\"estoque\":20}", consulta.body());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void cadastroPelaApiRejeitaEstoqueInicialInvalidoSemCriarProduto() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/loja", new LojaController(new LojaService()));
        server.start();

        try {
            URI baseUri = URI.create("http://127.0.0.1:" + server.getAddress().getPort());
            HttpClient client = HttpClient.newHttpClient();
            URI produtoUri = baseUri.resolve("/loja/produto");

            HttpResponse<String> negativo = enviar(client, produtoUri, "POST",
                    "{\"codigo\":123,\"preco\":59.90,\"estoque\":-1}");
            HttpResponse<String> fracionario = enviar(client, produtoUri, "POST",
                    "{\"codigo\":123,\"preco\":59.90,\"estoque\":2.5}");
            HttpResponse<String> texto = enviar(client, produtoUri, "POST",
                    "{\"codigo\":123,\"preco\":59.90,\"estoque\":\"20\"}");
            HttpResponse<String> consulta = enviar(client, baseUri.resolve("/loja/produto/123/estoque"), "GET", "");

            assertEquals(400, negativo.statusCode());
            assertEquals("{\"erro\":\"O estoque inicial deve ser maior ou igual a zero\"}", negativo.body());
            assertEquals(400, fracionario.statusCode());
            assertEquals("{\"erro\":\"Campo 'estoque' deve ser um inteiro\"}", fracionario.body());
            assertEquals(400, texto.statusCode());
            assertEquals("{\"erro\":\"Campo 'estoque' deve ser numérico\"}", texto.body());
            assertEquals(404, consulta.statusCode());
        } finally {
            server.stop(0);
        }
    }

    private HttpResponse<String> enviar(HttpClient client, URI uri, String metodo, String corpo)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("Content-Type", "application/json")
                .method(metodo, HttpRequest.BodyPublishers.ofString(corpo))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
