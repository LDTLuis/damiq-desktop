# ui — interface do DAMIQ Desktop (JavaFX)

Adaptador de entrada da arquitetura hexagonal: as telas chamam os **casos de uso** do módulo `aplicacao` e
nada mais. A tarefa `verificarArquitetura` quebra o build se o `ui` depender de outro módulo. O que cada caso de
uso recebe, devolve, quem pode chamar e que erros dá está no doc
[DAMIQ Desktop — Funções e endpoints](https://claude.ai/artifact/ADY3KDv2VVz6tuFPTsJw3D). O guia completo do
front, com o registro do que muda a cada entrega, é o
[DAMIQ Desktop — Guia do front](https://claude.ai/artifact/8osLAAZpbXRrxH5J9U31tB).

## Pastas

```
ui/src/main/java/br/com/damiq/desktop/ui/
├── comum/          navegação, execução em segundo plano, mensagens de erro, formatação, avisos em tempo real
├── acesso/         Entrar e Trocar senha (UC-01)
├── principal/      janela principal e menu conforme as permissões
├── painel/         painel de monitoramento e importação de leituras (UC-03, UC-09)
├── notificacao/    notificações e quem acionar no PAE (UC-06, UC-07)
├── emergencia/     emergência do PAE (UC-11)
├── calculo/        cálculos de engenharia (UC-08)
├── auditoria/      consulta da auditoria (UC-15)
└── administracao/  desbloquear usuário, apagar dados de teste, excluir barragem (UC-14)

ui/src/main/resources/br/com/damiq/desktop/ui/
├── <mesmas pastas das telas>/   arquivos .fxml de cada tela
├── estilos/                     folhas de estilo (.css)
└── imagens/                     ícones e imagens
```

## Cada tela

| Peça | Onde | Papel |
|---|---|---|
| Visão | `resources/.../<tela>/<nome>.fxml` | Layout |
| Controlador | `<tela>/<Nome>Controlador.java` | Liga a visão aos casos de uso (recebidos no construtor) e trata os erros |
| Modelo da tela | `<tela>/<Nome>Modelo.java` | Estado em propriedades JavaFX; testável sem abrir janela |

## Regras

1. A barragem vem da `Sessao` depois de `Entrar`; não existe escolha de barragem na tela.
2. O menu mostra só o que `usuario.permite(...)` libera; o back confere de novo.
3. Casos de uso que chamam o motor (importar, processar, calcular) rodam em segundo plano, nunca na thread da tela.
4. Exceções da aplicação (`EntradaRecusadaException`, `AcessoNegadoException`, `IllegalArgumentException`)
   viram mensagens ao usuário, com os textos do catálogo de mensagens da documentação acadêmica (seção 2.4).
5. Os controladores são criados pelo módulo `inicializacao` (Spring), que entrega os casos de uso; o `ui` não
   conhece o Spring.

## Estado

JavaFX 21.0.13 (linha LTS; a 24 em diante exige JDK 22) pelo plugin `org.openjfx.javafxplugin`, aplicado também
na `inicializacao`, que monta o aplicativo. A `inicializacao` sobe o back e só então chama `AplicativoDamiq.abrir`;
os controladores são beans protótipo da `ConfiguracaoInterface`, entregues ao `FXMLLoader` pelo `Navegador`.

| Tela | Peças | Situação |
|---|---|---|
| Entrar e Trocar senha (`acesso`) | `EntrarControlador`/`Modelo`, `TrocarSenhaControlador`/`Modelo`, `entrar.fxml`, `trocar-senha.fxml` | prontas; Trocar senha também pelo menu do usuário (com "Cancelar") |
| Janela principal (`principal`) | `PrincipalControlador`/`Modelo`, `ItemMenu`, `principal.fxml` | pronta: barra de contexto (barragem, nível do PAE, menu do usuário), trilho de módulos, barra de status |
| Visão geral (`painel`) | `PainelControlador`/`Modelo`, `LinhaInstrumento`, `LinhaNotificacao`, `LinhaCalculo`, `PontoGrafico`, `LimiteGrafico`, `ResumoImportacao`, `painel.fxml` | pronta: situação, instrumentos, série, últimos cálculos, "Requer atenção" recolhível, importação |
| Configurações (`configuracao`) | `ConfiguracoesControlador`, `configuracoes.fxml` | pronta: Aparência (tema escuro, padrão, ou claro) |
| Demais (`notificacao`, `emergencia`, `calculo`, `auditoria`, `administracao`) | — | aparecem desativadas no trilho |

## Linguagem visual ("bancada técnica", paleta Grafite + Turquesa)

- **Temas:** `estilos/tema-escuro.css` (padrão) e `estilos/tema-claro.css` só definem os tokens de cor
  (`-d-fundo`, `-d-painel`, `-d-elevado`, `-d-linha`, `-d-texto`, `-d-texto-sec`, `-d-identidade`, `-d-serie`, `-d-ok`,
  `-d-aviso`, `-d-alerta`, `-d-critico`, `-d-info`, `-d-pae-*`...). `estilos/damiq.css` estiliza os componentes usando
  os tokens pelo nome; nunca escreva uma cor fixa num componente. O `Navegador` carrega o tema e depois o
  `damiq.css`; `aplicarTema` troca o tema na hora e o guarda (`PreferenciasInterface`, preferências do aparelho).
- **Fontes:** IBM Plex Sans (interface) e IBM Plex Mono (números, códigos, datas, unidades), em `fontes/` (licença
  OFL em `fontes/OFL.txt`), carregadas pelo `AplicativoDamiq`. Use a classe `mono` para texto técnico.
- **Estados:** sempre símbolo e texto (`Formatos.estado`: ● normal, ▲ aviso, ◆ alerta, ■ crítico), com as classes
  `estado-ok|aviso|alerta|critico`. O nível do PAE é sempre escrito (`Formatos.nivelResposta`); a cor do PAE só
  aparece no quadrado da barra de contexto. A cor de identidade (turquesa) é só para seleção e ação principal.
- **Composição:** linhas finas (`faixa-situacao`, `bloco-situacao`, `lista-secao`, `linha-lista`) em vez de cartões;
  tabelas com `tabela-tecnica` (linhas de 34 px, números à direita); controles de 28 px e raio 4 px.
- **Peças comuns (`comum`):** `Navegador` (troca de telas e tema), `SegundoPlano` (casos de uso em `Task`,
  resultado na thread da tela), `Mensagens`/`Mensagem` (exceção → texto do catálogo), `Formatos` (datas no fuso
  America/Sao_Paulo, números, rótulos, símbolos de estado), `Avisos` (diálogos) e `AplicativoDamiq`.
- **Barra de status:** recolhe para baixo pela seta no fim dela; escondida, sobra uma alça de 14 px com a seta para
  mostrá-la. A escolha fica nas `PreferenciasInterface`, como o tema.
- **Compartilhado:** `SituacaoAtual` (nível do PAE e contador de notificações que a janela principal mostra; quem
  consulta a situação atualiza) e `EstadoAplicativo` (versão do motor para a barra de status).
- **Gráficos (`LineChart`):** altura fixa, legenda própria, limites tracejados; o gráfico redefine as classes das
  marcas ao incluí-las, então as classes (`ponto-leitura`, `marcador-*`) entram depois de montar a série.

Padrão para agentes (Claude Code): a skill [`desktop-javafx-implementation`](../.claude/skills/desktop-javafx-implementation/SKILL.md)
resume este README, as regras do Guia do front, o protótipo na canvas, a conferência rodando o app e a
documentação a atualizar; mantenha-a em dia quando o padrão mudar.

Protótipos e decisões: canvas "DAMIQ — Protótipos da tela principal" (página "Redesign · bancada técnica").

Testes: modelos das telas, `Mensagens`, `Formatos`, `Tema`/`PreferenciasInterface` e `SituacaoAtual` com JUnit em
`ui/src/test`, sem abrir janela (o CI do Ubuntu não tem tela). Para ver as telas com dados, use
[`docs/demonstracao`](../docs/demonstracao/README.md).
