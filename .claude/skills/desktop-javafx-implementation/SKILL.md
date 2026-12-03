---
name: desktop-javafx-implementation
description: >-
  Padrão para criar ou alterar telas JavaFX do DAMIQ Desktop (módulo ui): protótipo na canvas antes, visão FXML +
  controlador + modelo testável, registro no Spring (ConfiguracaoInterface), item do trilho por permissão,
  linguagem visual "bancada técnica" (paleta Grafite + Turquesa, tokens -d-*, IBM Plex, estado com símbolo, nível
  do PAE escrito), casos de uso em segundo plano, erros pelo catálogo, testes sem janela, conferência rodando o
  app e documentação a atualizar. Use em qualquer pedido de tela, componente, estilo, tema, gráfico ou ajuste de
  layout do Desktop.
---

# DAMIQ Desktop · padrão das telas JavaFX

Fontes de verdade, nesta ordem: `docs/estado-do-projeto.md` (decisão 20 = linguagem visual), `ui/README.md`
(seção "Linguagem visual"), Guia do front (https://claude.ai/artifact/8osLAAZpbXRrxH5J9U31tB) e Funções e
endpoints (https://claude.ai/artifact/ADY3KDv2VVz6tuFPTsJw3D). Se algo aqui divergir deles, eles valem: avise e
corrija esta skill.

## 1. Antes de escrever código

1. **Só o que o back tem.** O `ui` depende só de `aplicacao` (a `verificarArquitetura` quebra o build). Confira
   o caso de uso, a permissão e as exceções em Funções e endpoints e no código (`aplicacao/.../*.java`). Tela sem
   caso de uso não existe: não simule. Área sem back (pontos de análise, vista da barragem, relatórios RF-07,
   exportação RF-10) não aparece na tela nem no trilho.
2. **A barragem vem da `Sessao`** (`sessao.barragem()`); nunca há escolha de barragem na tela (decisão 13).
3. **Decisões abertas:** liste e confirme com o usuário antes de implementar (texto simples numerado, com a
   recomendação), salvo quando ele já respondeu.
4. **Protótipo primeiro**, na canvas https://claude.ai/artifact/G3BH8QCgECpBgVVKCeooLb, página "Redesign ·
   bancada técnica": desenhe a tela, confira a renderização (seção 7) e só implemente no JavaFX depois de o
   usuário aprovar. Re-leia `project/canvas.json` antes de mexer no índice.

## 2. Estrutura de uma tela

Pacote `br.com.damiq.desktop.ui.<area>` (`acesso`, `principal`, `painel` = Visão geral, `notificacao`,
`emergencia`, `calculo`, `auditoria`, `administracao`, `configuracao`), com `package-info.java`.

| Peça | Arquivo | Regra |
|---|---|---|
| Visão | `ui/src/main/resources/br/com/damiq/desktop/ui/<area>/<nome>.fxml` | `fx:controller` apontando para o controlador; minúsculas com hífen (`trocar-senha.fxml`) |
| Controlador | `<Nome>Controlador.java` | Recebe casos de uso e peças comuns **no construtor**; `@FXML` só para componentes; fino, sem regra de negócio |
| Modelo | `<Nome>Modelo.java` | Estado em propriedades JavaFX (`StringProperty`, `ObservableList`...), sem `Node`/`Stage`/`Alert`; transforma os retornos dos casos de uso nos textos da tela; testável com JUnit |
| Linhas | records (`LinhaInstrumento`, `LinhaNotificacao`...) | Textos já formatados + a `Severidade` para o estilo |

Para a tela existir no app:
- **Bean protótipo** em `inicializacao/.../ConfiguracaoInterface.java` (`@Scope(SCOPE_PROTOTYPE)`), com as
  dependências no construtor. O `Navegador` cria controladores por `contexto::getBean`; o `ui` não importa Spring.
- **Trilho:** em `ItemMenu`, preencha `visao` com o caminho do FXML (nulo = desativado) e as permissões que
  mostram o item. Só os módulos do back aparecem; Configurações fica no pé.
- Teste em `ConfiguracaoInterfaceTest` que o controlador novo é protótipo.

## 3. Regras de comportamento

- **Segundo plano:** toda chamada a caso de uso que toca banco ou motor vai por `SegundoPlano.executar(trabalho,
  aoConcluir, aoFalhar)`; o resultado volta na thread da tela. Consultas que a tela precisa juntas vão num
  `record` só (ex.: `PainelControlador.Dados`).
- **Erros:** `mensagens.de(erro, sessao.usuario())` → `Avisos.mostrar(...)`; se `voltarParaEntrar()`, encerre a
  sessão e `navegador.irParaEntrar()`. Textos do catálogo (seção 2.4 da doc acadêmica); nunca pilha de erro.
- **Permissão:** esconda o que o usuário não pode (`usuario.permite(Permissao.X)`); o back confere de novo.
- **Senha:** sempre `char[]`, apagada depois (`Arrays.fill(senha, '\0')`).
- **Datas:** o back devolve UTC; formate com `Formatos` (fuso America/Sao_Paulo): `dataHora`, `dataHoraCurta`,
  `dia` (eixos de gráfico), `numero`, `valor`.
- **Compartilhado:** `SituacaoAtual` (nível do PAE e contador de notificações que a janela principal mostra; quem
  consulta ou altera a situação atualiza), `EstadoAplicativo` (versão do motor), `PreferenciasInterface` (tema,
  barra de status; ficam no aparelho, não no banco).

## 4. Linguagem visual "bancada técnica"

- **Nada de painel genérico:** sem menu largo + cabeçalho + grade de cartões, sem selos coloridos para informação
  simples, sem gradiente ou sombra decorativa. Use linhas finas (`faixa-situacao`, `bloco-situacao`,
  `lista-secao`, `linha-lista`), `tabela-tecnica` (linhas de 34 px, números à direita), controles de 28 px e raio
  4 px. Cartão só com justificativa funcional.
- **Cores só por tokens** (`-d-fundo`, `-d-painel`, `-d-elevado`, `-d-linha`, `-d-linha-suave`, `-d-texto`,
  `-d-texto-sec`, `-d-texto-fraco`, `-d-identidade`, `-d-sobre-identidade`, `-d-selecao`, `-d-serie`, `-d-ok`,
  `-d-aviso`, `-d-alerta`, `-d-critico`, `-d-info`, `-d-pae-*`), definidos em `estilos/tema-escuro.css` (padrão) e
  `estilos/tema-claro.css`. Componentes em `estilos/damiq.css`. Nunca cor fixa em componente nem `setStyle` com
  cor. A identidade (turquesa) é só seleção e ação principal (`botao-principal`).
- **Fontes:** IBM Plex Sans na interface; classe `mono` (IBM Plex Mono) para números, códigos, datas e unidades.
- **Estado:** sempre símbolo e texto (`Formatos.estado`: ● normal, ▲ aviso, ◆ alerta, ■ crítico) com as classes
  `estado-ok|aviso|alerta|critico` (`PainelModelo.estilo`). Nunca só cor.
- **Nível do PAE:** sempre escrito (`Formatos.nivelResposta`, "Nível 2 – amarelo"); a cor do PAE só no quadrado
  da barra de contexto. O nível 1 é verde e já é emergência: verde ≠ normal no PAE.
- **Painéis laterais** recolhem para o lado (faixa de 44 px com seta, ícone, contador e título vertical); a barra
  de status recolhe para baixo (alça de 14 px).
- **Gráficos (`LineChart`):** altura fixa (min = pref = max), `setAnimated(false)`, legenda própria, limites como
  séries tracejadas. O gráfico **substitui** as classes das marcas ao incluí-las: guarde as suas nas
  `getProperties()` do nó e aplique depois de `getData().setAll(...)`; nos seletores CSS inclua
  `.chart-line-symbol` para vencer o padrão.
- **Tema claro** precisa funcionar: confira as duas variantes.

## 5. Testes

- Modelos, `Formatos`, `Mensagens`, preferências: JUnit em `ui/src/test`, **sem abrir janela** (o CI do Ubuntu
  não tem tela). Dados de exemplo em `ui/src/test/.../Exemplos.java`.
- Build obrigatório: `DAMIQ_MOTOR_OBRIGATORIO=true ./gradlew build`, todos verdes, nenhum pulado; confira os
  testes novos em `*/build/test-results`. Nesta máquina um hook bloqueia `./gradlew` no Bash: rode pela
  ferramenta `ctx_execute` do context-mode, filtrando a saída (grep BUILD/error/FAILED).

## 6. Conferir rodando (obrigatório antes do PR)

- Dados: `docs/demonstracao` (barragem de teste, `admin.demo`, `eng.demo`, `tecnico.demo`, senha
  `Demo2026damiq`; importar `1-historico-normal.csv` e `2-subida-pressao-alerta.csv` gera nível 2 – amarelo e 2
  notificações no PZ-01). Copie `docs/demonstracao/dados` para uma pasta temporária e rode com
  `-Ddamiq.dados.diretorio=<tmp> -Ddamiq.motor.python=<raiz>/.motor/Scripts/python.exe`
  depois de `:inicializacao:installDist`.
- O Orca (`orca computer`) não digita em `PasswordField` nem conduz o `FileChooser` nativo, e não use
  `--restore-window` sem pedir. Use um **piloto local fora do repositório** (scratchpad), no pacote
  `br.com.damiq.desktop.inicializacao`, compilado com `javac` contra `inicializacao/build/install/inicializacao/lib/*`:
  replica o `DamiqDesktop.main` (`prepararBack` é package-private), preenche os `PasswordField` por `lookup` e
  importa o CSV quando aparece um arquivo de comando. Clique e leia a janela com `orca computer` (app `pid:<java>`).
- Confira os temas escuro e claro e o redimensionamento. Ao terminar, volte ao tema escuro e à barra de status
  visível (ficam no registro do Windows) e feche o app.

## 7. Protótipo na canvas (sempre junto)

- Toda mudança de tela no app vai também para a canvas, no mesmo turno, sem perguntar; app e protótipo coerentes
  (o protótipo não mostra o que o app não tem).
- Arquivos em `project/*.dc.html` (formato Design Component); a Visão geral aceita o prop `tema`
  (`escuro`, `claro`). Texto com `{{hole}}` dentro de `<text>` de SVG não renderiza: use texto HTML por cima.
- Renderização: baixe `artifact-type/dc-runtime.js` (Artifact read com `path`) como `support.js` ao lado dos
  `.dc.html`, sirva com `python -m http.server 8765 --bind 127.0.0.1` e abra no navegador do Orca
  (`tab create` / `goto`; `viewport --width 1440` de novo após cada reload). O navegador do Orca não tem sessão no
  claude.ai.

## 8. Entrega

- Branch `feat/...`, commits e PR em português; commits terminam com
  `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`, PR com
  `🤖 Generated with [Claude Code](https://claude.com/claude-code)`. Merge (`gh pr merge --merge --delete-branch`)
  só quando o usuário pedir. Sem migração nova sem confirmar.
- Documentação, sempre (Claude Docs; carregue a skill de docs antes, nunca web-fetch):
  1. Guia do front: linha no topo do "Registro de mudanças" (Data | Entrega (PR) | O que mudou no front | O que
     fazer) e a Situação em "Telas planejadas"; seção "Linguagem visual" se o padrão mudar.
  2. Funções e endpoints: seção 12 (o que cada tela chama, permissão, comportamento) e a data.
  3. Documentação acadêmica (https://claude.ai/code/artifact/bfbfa91b-8d11-4cd8-877c-f2870c2b2446): linha na
     tabela de versões, versão no cabeçalho, casos de uso (1.3.2), 2.3, 3.1.2, 3.1.4 e as mensagens do catálogo
     (2.4) que passarem a aparecer.
  4. No PR: `docs/estado-do-projeto.md` e `ui/README.md` (e o roteiro de `docs/demonstracao` se o fluxo mudar).
- No relatório final: o que foi conferido rodando, o que não foi (ex.: seletor de arquivos), as decisões tomadas
  sem o usuário e o que mudou em cada documento.

## 9. Máquina (Windows + OneDrive)

Git Bash com caminhos `/`; scripts grandes gravados no scratchpad e rodados com `python`. Se arquivos "sumirem"
(`git status` com muitos D), restaure com `git checkout` antes de tudo. Não exponha e-mail ou dados pessoais do
usuário em serviços externos.
