package br.com.damiq.desktop.infraestrutura.motor;

import br.com.damiq.desktop.aplicacao.motor.DescricaoCalculo;
import br.com.damiq.desktop.aplicacao.motor.FalhaMotorException;
import br.com.damiq.desktop.aplicacao.motor.ResultadoCalculo;
import br.com.damiq.desktop.aplicacao.motor.ValorEntrada;
import br.com.damiq.desktop.dominio.alerta.Severidade;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * Tradução dos cálculos de engenharia entre o JSON do contrato 1.0 (seção 6) e os tipos da aplicação. Escrita à
 * mão, como a do {@code processar_lote}, a partir das respostas reais do motor 1.0.1. A mesma forma é usada para
 * gravar o cálculo no banco, então o que fica gravado é a resposta do motor como ela veio.
 */
public final class ContratoCalculo {

    public static final JsonMapper JSON = JsonMapper.builder().build();

    private static final JsonNodeFactory NOS = JsonNodeFactory.instance;

    private ContratoCalculo() {}

    /** Item de {@code calculos[]} de {@code listar_calculos}. */
    static DescricaoCalculo descricao(JsonNode no) {
        var limites = new ArrayList<DescricaoCalculo.Limite>();
        for (var limite : no.path("limites")) {
            limites.add(new DescricaoCalculo.Limite(
                    texto(limite, "nome"), texto(limite, "descricao"), limite.path("padrao").asDouble()));
        }
        return new DescricaoCalculo(texto(no, "id"), texto(no, "modulo"), texto(no, "titulo"), texto(no, "fonte"),
                campos(no.path("entradas")), limites);
    }

    private static List<DescricaoCalculo.Campo> campos(JsonNode lista) {
        var campos = new ArrayList<DescricaoCalculo.Campo>();
        for (var c : lista) {
            var tipo = "tabela".equals(texto(c, "tipo")) ? DescricaoCalculo.TipoCampo.TABELA : DescricaoCalculo.TipoCampo.NUMERO;
            var unidades = new ArrayList<String>();
            c.path("unidades_aceitas").forEach(u -> unidades.add(u.asString()));
            campos.add(new DescricaoCalculo.Campo(
                    texto(c, "nome"),
                    tipo,
                    texto(c, "descricao"),
                    texto(c, "unidade"),
                    unidades,
                    c.path("obrigatoria").asBoolean(false),
                    numero(c, "padrao"),
                    numero(c, "minimo"),
                    c.path("minimo_inclusivo").asBoolean(true),
                    numero(c, "maximo"),
                    c.path("maximo_inclusivo").asBoolean(true),
                    c.path("inteiro").asBoolean(false),
                    c.hasNonNull("min_linhas") ? c.get("min_linhas").asInt() : null,
                    tipo == DescricaoCalculo.TipoCampo.TABELA ? campos(c.path("colunas")) : List.of()));
        }
        return campos;
    }

    /** {@code entradas} da requisição: número puro, {@code {"valor", "unidade"}} ou lista de linhas. */
    public static ObjectNode entradas(Map<String, ValorEntrada> entradas) {
        var objeto = NOS.objectNode();
        entradas.forEach((nome, valor) -> objeto.set(nome, valor(valor)));
        return objeto;
    }

    private static JsonNode valor(ValorEntrada valor) {
        return switch (valor) {
            case ValorEntrada.Numero n when n.unidade() == null -> NOS.numberNode(n.valor());
            case ValorEntrada.Numero n -> NOS.objectNode().put("valor", n.valor()).put("unidade", n.unidade());
            case ValorEntrada.Tabela t -> {
                var linhas = NOS.arrayNode();
                for (var linha : t.linhas()) {
                    var objeto = NOS.objectNode();
                    linha.forEach((coluna, numero) -> objeto.set(coluna, valor(numero)));
                    linhas.add(objeto);
                }
                yield linhas;
            }
        };
    }

    /** Lê as entradas gravadas (a forma da requisição). */
    public static Map<String, ValorEntrada> entradas(JsonNode objeto) {
        var entradas = new LinkedHashMap<String, ValorEntrada>();
        for (var campo : objeto.properties()) {
            entradas.put(campo.getKey(), valorEntrada(campo.getValue()));
        }
        return entradas;
    }

    private static ValorEntrada valorEntrada(JsonNode no) {
        if (no.isArray()) {
            var linhas = new ArrayList<Map<String, ValorEntrada.Numero>>();
            for (var linha : no) {
                var celulas = new LinkedHashMap<String, ValorEntrada.Numero>();
                for (var celula : linha.properties()) {
                    celulas.put(celula.getKey(), (ValorEntrada.Numero) valorEntrada(celula.getValue()));
                }
                linhas.add(celulas);
            }
            return new ValorEntrada.Tabela(linhas);
        }
        if (no.isObject()) {
            if (no.path("valor").isArray()) {
                // forma da resposta: {"valor": [linhas], "unidade": null}
                return valorEntrada(no.get("valor"));
            }
            return new ValorEntrada.Numero(no.path("valor").asDouble(), texto(no, "unidade"));
        }
        return ValorEntrada.Numero.de(no.asDouble());
    }

    /** Resposta OK de {@code calcular}. */
    public static ResultadoCalculo resultado(JsonNode resposta) {
        var calculo = resposta.path("calculo");
        if (!calculo.isObject()) {
            throw new FalhaMotorException("Resposta de calcular sem o campo 'calculo'");
        }
        var itens = new ArrayList<ResultadoCalculo.Item>();
        for (var r : resposta.path("resultados")) {
            itens.add(new ResultadoCalculo.Item(texto(r, "calculo"), texto(r, "descricao"), numero(r, "valor"),
                    texto(r, "unidade"), severidade(texto(r, "status")), numero(r, "limite"), textos(r.path("premissas")),
                    texto(r, "fonte"), texto(r, "rotulo")));
        }
        var graficos = new ArrayList<ResultadoCalculo.Grafico>();
        for (var g : resposta.path("graficos")) {
            graficos.add(new ResultadoCalculo.Grafico(texto(g, "tipo"), Path.of(texto(g, "arquivo"))));
        }
        var versao = resposta.path("versao_config");
        return new ResultadoCalculo(
                texto(calculo, "id"),
                texto(calculo, "titulo"),
                texto(calculo, "fonte"),
                entradas(resposta.path("entradas")),
                itens,
                memoria(resposta.path("memoria")),
                severidade(texto(resposta, "status_calculo")),
                graficos,
                versao.isNull() || versao.isMissingNode() ? null : versao.asString());
    }

    private static ResultadoCalculo.Memoria memoria(JsonNode memoria) {
        var passos = new ArrayList<ResultadoCalculo.Passo>();
        for (var p : memoria.path("passos")) {
            passos.add(new ResultadoCalculo.Passo(texto(p, "descricao"), texto(p, "formula"), texto(p, "substituicao"),
                    numero(p, "valor"), texto(p, "unidade")));
        }
        var tabelas = new ArrayList<ResultadoCalculo.Tabela>();
        for (var t : memoria.path("tabelas")) {
            var colunas = new ArrayList<ResultadoCalculo.Coluna>();
            t.path("colunas").forEach(c -> colunas.add(new ResultadoCalculo.Coluna(texto(c, "nome"), texto(c, "unidade"))));
            var linhas = new ArrayList<List<String>>();
            for (var linha : t.path("linhas")) {
                var celulas = new ArrayList<String>();
                linha.forEach(celula -> celulas.add(celula.isNull() ? null : celula.asString()));
                linhas.add(celulas);
            }
            tabelas.add(new ResultadoCalculo.Tabela(texto(t, "titulo"), colunas, linhas));
        }
        return new ResultadoCalculo.Memoria(
                passos, textos(memoria.path("premissas")), textos(memoria.path("conclusoes")), tabelas);
    }

    /** O resultado na forma da resposta de {@code calcular}, para gravar no banco. */
    public static ObjectNode json(ResultadoCalculo r) {
        var resposta = NOS.objectNode();
        resposta.putObject("calculo").put("id", r.calculo()).put("titulo", r.titulo()).put("fonte", r.fonte());
        resposta.put("versao_config", r.versaoConfiguracao());
        resposta.put("status_calculo", r.status().name());
        var entradas = resposta.putObject("entradas");
        r.entradas().forEach((nome, valor) -> entradas.set(nome, switch (valor) {
            case ValorEntrada.Numero n -> NOS.objectNode().put("valor", n.valor()).put("unidade", n.unidade());
            case ValorEntrada.Tabela t -> NOS.objectNode().putNull("unidade").set("valor", valor(t));
        }));
        var itens = resposta.putArray("resultados");
        for (var i : r.resultados()) {
            var item = itens.addObject().put("calculo", i.id()).put("descricao", i.descricao());
            item.put("valor", i.valor()).put("unidade", i.unidade()).put("status", i.status().name());
            item.put("limite", i.limite()).put("fonte", i.fonte()).put("rotulo", i.rotulo());
            textos(item.putArray("premissas"), i.premissas());
        }
        var memoria = resposta.putObject("memoria");
        var passos = memoria.putArray("passos");
        for (var p : r.memoria().passos()) {
            passos.addObject().put("descricao", p.descricao()).put("formula", p.formula())
                    .put("substituicao", p.substituicao()).put("valor", p.valor()).put("unidade", p.unidade());
        }
        textos(memoria.putArray("premissas"), r.memoria().premissas());
        textos(memoria.putArray("conclusoes"), r.memoria().conclusoes());
        var tabelas = memoria.putArray("tabelas");
        for (var t : r.memoria().tabelas()) {
            var tabela = tabelas.addObject().put("titulo", t.titulo());
            var colunas = tabela.putArray("colunas");
            t.colunas().forEach(c -> colunas.addObject().put("nome", c.nome()).put("unidade", c.unidade()));
            var linhas = tabela.putArray("linhas");
            t.linhas().forEach(linha -> textos(linhas.addArray(), linha));
        }
        var graficos = resposta.putArray("graficos");
        r.graficos().forEach(g -> graficos.addObject().put("tipo", g.tipo()).put("arquivo", g.arquivo().toString()));
        return resposta;
    }

    private static void textos(ArrayNode lista, List<String> textos) {
        textos.forEach(lista::add);
    }

    private static List<String> textos(JsonNode lista) {
        var textos = new ArrayList<String>();
        lista.forEach(t -> textos.add(t.asString()));
        return textos;
    }

    private static Severidade severidade(String status) {
        try {
            return Severidade.valueOf(status);
        } catch (RuntimeException e) {
            throw new FalhaMotorException("Status de cálculo desconhecido: " + status, e);
        }
    }

    private static String texto(JsonNode no, String campo) {
        var valor = no.path(campo);
        return valor.isNull() || valor.isMissingNode() ? null : valor.asString();
    }

    private static Double numero(JsonNode no, String campo) {
        var valor = no.path(campo);
        return valor.isNumber() ? valor.asDouble() : null;
    }
}
