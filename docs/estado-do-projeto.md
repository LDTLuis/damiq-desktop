# DAMIQ Desktop — estado do projeto e guia para continuar

Registro de 01/10/2026, atualizado até o redesign da Visão geral (03/12/2026). Ponto de partida para continuar o desenvolvimento do back do
Desktop em outra conversa: o que existe, as decisões tomadas, como trabalhar e o que falta.

> **Para iniciar uma nova conversa:** peça para ler este arquivo e o
> [`decisoes-back-desktop.md`](https://github.com/LDTLuis/modulo-calculo-api/blob/main/docs/desktop/decisoes-back-desktop.md)
> do repositório do motor (seções 1 a 6), e então indique a próxima entrega (seção 8).

---

## 1. Contexto

| Item | Onde |
|---|---|
| Repositório do Desktop | [`LDTLuis/damiq-desktop`](https://github.com/LDTLuis/damiq-desktop) (público), pasta local `Projeto-DAMIQ/damiq-desktop` |
| Motor de cálculo (Python) | [`LDTLuis/modulo-calculo-api`](https://github.com/LDTLuis/modulo-calculo-api), release **v1.0.1**, contrato JSON **1.0** |
| Decisões iniciais do back | `docs/desktop/decisoes-back-desktop.md` no repositório do motor |
| Requisitos, stack, PAE, apostila | `Projeto-DAMIQ/1. Documentos/` (requisitos RF-01 a RF-13, `Stack DAMIQ.xlsx`, `Documentos Professor/`) |
| Guia da configuração da Central | `Projeto-DAMIQ/1. Documentos/Documentos Central de Configuração Web/guia-configuracao-v1.pdf` |
| Contrato do cadastro de barragens | [`docs/central/cadastro-barragens.md`](central/cadastro-barragens.md) (neste repositório) |
| Contrato do cadastro de usuários | [`docs/central/cadastro-usuarios.md`](central/cadastro-usuarios.md) (neste repositório) |
| Documentação acadêmica (requisitos, casos de uso, modelo e dicionário de dados) | [Claude Docs](https://claude.ai/code/artifact/bfbfa91b-8d11-4cd8-877c-f2870c2b2446); atualizar quando uma entrega mudar requisitos, casos de uso ou o banco |

**Stack:** Java 21, Gradle 9.8 (wrapper), Spring Context + Spring Events, SQLite JDBC + Flyway 13, Jackson 3,
SLF4J + Logback, JUnit 5 + Mockito, Apache POI 5.5, Spring Security Crypto 7.1 (só o bcrypt), JavaFX 21.0.13, fontes IBM Plex (OFL)
(linha LTS, plugin `org.openjfx.javafxplugin` 0.1.0). Sem Spring Boot nem JPA (JDBC puro).

## 2. Como rodar

```bash
# motor (uma vez): Python 3.13 com o wheel da release, em .motor na raiz
py -3.13 -m venv .motor
.motor/Scripts/python -m pip install https://github.com/LDTLuis/modulo-calculo-api/releases/download/v1.0.1/damiq_calc-1.0.1-py3-none-any.whl

./gradlew build                 # compila, testa (inclusive com o motor real) e verifica a arquitetura
./gradlew :inicializacao:run    # sobe o back e abre a janela (tela Entrar)
```

- **Demonstração:** [`docs/demonstracao/`](demonstracao/README.md) tem uma barragem de teste, três usuários (senha
  `Demo2026damiq`), a configuração de monitoramento e dois CSV (um normal, outro que dispara alerta), com o passo a
  passo para rodar numa pasta temporária.

- `DAMIQ_MOTOR_OBRIGATORIO=true` faz os testes de integração falharem (em vez de serem pulados) sem o motor —
  é assim no CI.
- Dados do usuário: `%APPDATA%\DAMIQ` (Windows) ou `~/.local/share/damiq` (Linux); `-Ddamiq.dados.diretorio`
  para outro lugar. Lá ficam `damiq.db`, `configuracoes/<barragem>.json`, `cadastro/barragens.json` e
  `cadastro/usuarios.json`.
- Para testar o app sem mexer nos seus dados, use uma pasta temporária:
  `JAVA_OPTS="-Ddamiq.dados.diretorio=<tmp> -Ddamiq.motor.python=<raiz>/.motor/Scripts/python.exe" inicializacao/build/install/inicializacao/bin/inicializacao`
  (depois de `./gradlew :inicializacao:installDist`; no Git Bash, use caminhos com `/`).

Propriedades (`-D`): `damiq.motor.python`, `damiq.motor.tempo-limite-s` (60), `damiq.motor.historico-por-instrumento`
(48), `damiq.dados.diretorio`, `damiq.banco.arquivo`, `damiq.configuracao.diretorio`, `damiq.cadastro.arquivo`,
`damiq.usuarios.arquivo`, `damiq.acesso.limite-tentativas` (5).

## 3. Arquitetura

DDD + hexagonal, em módulos Gradle; a tarefa `verificarArquitetura` (no `build`) quebra o build se as regras
forem violadas.

| Módulo | Conteúdo | Depende de |
|---|---|---|
| `dominio` | Entidades e regras, Java puro (records/enums) | nada, nem bibliotecas |
| `aplicacao` | Casos de uso e portas (interfaces) | `dominio` (+ SLF4J) |
| `infraestrutura` | Adapters: motor (ProcessBuilder), SQLite (JDBC/Flyway), arquivos, CSV/XLSX | `aplicacao`, `dominio` |
| `inicializacao` | Spring Context (`ConfiguracaoAplicacao`), `DamiqDesktop` (main), ouvintes de eventos | todos |
| `ui` | JavaFX (Pedro): pastas por área (`comum`, `acesso`, `principal`, `painel`, `notificacao`, `emergencia`, `calculo`, `auditoria`, `administracao`); padrão visão FXML + controlador + modelo da tela, descrito em `ui/README.md`. Prontas: Entrar, Trocar senha, janela principal e painel | só `aplicacao` |

Pacote base `br.com.damiq.desktop`. Versões em `gradle/libs.versions.toml`; convenções em
`build-logic/src/main/kotlin/damiq.java.gradle.kts`.

### O que existe (casos de uso)

| Área | Casos de uso / peças | PR |
|---|---|---|
| Motor | Porta `MotorCalculo` (`info`, `validarConfiguracao`, `processarLote`), adapter `MotorCalculoProcessBuilder` (arquivos UTF-8, tempo limite, encerra processos filhos, códigos de saída 0/1/2), DTOs `RequisicaoMotor`/`RespostaMotor` escritos à mão + `TraducaoContrato`; `VerificarCompatibilidadeMotor` (contrato 1.x) | #3, #5 |
| Configuração | `AtualizarConfiguracao`: lê `configuracoes/<barragem>.json`, valida no motor, ativa se válida, senão mantém a vigente | #4 |
| Medições | `ProcessarMedicoes`: configuração vigente + histórico (48 por instrumento) → motor → grava processamento, medições, rejeições, lacunas, alertas numa transação; reimportação não duplica | #6 |
| Importação | `ImportarMedicoes` + `LeitorArquivoLeiturasPadrao`: CSV (`;`/`,`/tab, UTF-8/Windows-1252) e XLSX/XLS; títulos flexíveis; rejeições com a linha do arquivo | #7 |
| Notificações | `NotificarAlertas` (uma aberta por barragem+instrumento+tipo; escala se mais grave; idempotente, recupera pendentes ao iniciar), `ReconhecerNotificacao`, `ConsultarNotificacoes`; eventos pelo Spring Events | #8 |
| Banco | Colunas de controle, `usuario` 1 = sistema, exclusão lógica, `LimparDadosTeste`, `ExcluirBarragem` | #9 |
| Barragens | `SincronizarBarragens` (cópia do cadastro da Central), `ConsultarBarragens`; catálogo padrão + grupos por barragem | #10 |
| Contatos do PAE | `contatos` no cadastro da Central (papel, meios na ordem de preferência, nível de acionamento, substituto); `ConsultarAcionamento`: quem acionar, em que ordem, para uma notificação ou nível, com pendências do cadastro | #12 |
| Usuários e acesso | `SincronizarUsuarios` (cópia dos usuários da Central), `Entrar` (senha conferida no aparelho com bcrypt; bloqueio após 5 tentativas), `Sessao` (usuário conectado: fornece a barragem e assina as alterações), `TrocarSenha` (obrigatória com `trocar_senha`), `DesbloquearUsuario`, `ControleAcesso` (perfil × `Permissao`, barragem do usuário) | RF-01 |
| Controle de acesso nos casos de uso | `ProcessarMedicoes` e `ImportarMedicoes` (registrar leituras), `ReconhecerNotificacao` (quem reconhece vem da sessão), `ConsultarNotificacoes`, `ConsultarAcionamento` e `ConsultarBarragens` (só a barragem do usuário; `doUsuario()` substitui a lista), `ExcluirBarragem` (nova permissão `EXCLUIR_BARRAGEM`, administrador) e `LimparDadosTeste` (administrador; só os dados de teste da barragem dele: processamentos, leituras, rejeições, lacunas, alertas e notificações) | RF-01 |
| Monitoramento (dashboard) | `ConsultarMonitoramento`: `situacao` (último processamento; por instrumento a última leitura, o alerta em andamento — o que termina na última leitura — e a notificação aberta mais grave; notificações abertas por severidade), `serie` (leituras com as marcações do motor, lacunas e alertas de um instrumento num `Periodo`) e `alertas` (histórico do período, mais recentes primeiro); porta `RepositorioMonitoramento` | RF-05 |
| Cálculos de engenharia | `ConsultarCatalogoCalculos` (catálogo do motor, guardado em memória), `ExecutarCalculo` (critérios da configuração vigente; grava todo cálculo bem-sucedido; gráfico na pasta `graficos/calculos/<barragem>/<uuid>`; entradas recusadas voltam com um erro por campo e nada é gravado), `ConsultarCalculos` (histórico, cálculo completo, `baixarGrafico`); `MotorCalculo.listarCalculos`/`calcular` com `ContratoCalculo`; permissão `EXECUTAR_CALCULOS` (padrão do engenheiro e do administrador, liberável para o técnico) | RF-04 |
| Auditoria | Gatilhos do banco gravam em `auditoria` toda alteração, exclusão lógica, restauração e exclusão física (teste) das 16 tabelas, com antes → depois só dos campos que mudaram (senha nunca gravada); `RepositorioAuditoria.registrarAcesso` grava os eventos de acesso (`Entrar`, `TrocarSenha`, `DesbloquearUsuario`), inclusive login desconhecido; `ConsultarAuditoria` (`listar` com `FiltroAuditoria` por período, tabela, registro, responsável e operação; `historico` de um registro); permissão `CONSULTAR_AUDITORIA` (administrador; liberável só para o engenheiro); `LimparDadosTeste` apaga também a auditoria de teste | RF-12 |
| Interface (JavaFX) | Linguagem visual "bancada técnica" (paleta Grafite + Turquesa; tokens em `estilos/tema-escuro.css`, padrão, e `tema-claro.css`; componentes em `damiq.css`; IBM Plex Sans e Mono). Telas: Entrar e Trocar senha (`ui/acesso`, troca também pelo menu do usuário); janela principal (`ui/principal`) com barra de contexto (barragem, nível do PAE escrito, menu do usuário), trilho de módulos por permissão (só Visão geral e Configurações ativas) e barra de status (motor, banco local, barragem de teste, fuso); Visão geral (`ui/painel`) com faixa de situação, tabela de instrumentos, série 7/30/90 dias com limites e símbolos de estado, últimos cálculos, "Requer atenção" recolhível e importação; Configurações › Aparência (`ui/configuracao`, tema guardado no aparelho). Peças comuns em `ui/comum`; controladores criados pelo Spring (`ConfiguracaoInterface`); dados de demonstração em `docs/demonstracao` | RF-09 |
| Emergência do PAE | `GerirEmergencia` (`declarar`, `alterarNivel`, `encerrar`; emite os formulários do PAE cap. 11 com `DocumentosPae`, em nome de quem emitiu: mensagem de notificação a cada declaração ou mudança de nível, declarações de início e encerramento nos níveis 2 e 3), `RegistrarAcionamentos` (`acionar`, `confirmarRecebimento`), `ConsultarEmergencias` (`aberta`, `listar`, `buscar`, com quem acionar e pendências: contato não acionado, recebimento não confirmado, nova comunicação atrasada); permissões `GERIR_EMERGENCIA` (engenheiro, administrador) e `REGISTRAR_ACIONAMENTOS` (todos); a `situacao()` do dashboard mostra a emergência aberta | RF-06, RF-08 |

Eventos (Spring Events, síncronos): `MedicoesProcessadas` → `OuvinteNotificacoes` → `NotificarAlertas` →
`NotificacaoEmitida` (`NOVA`/`ESCALADA`/`REPETIDA`); `NotificacaoReconhecida`. A interface vai ouvir os de
notificação.

Inicialização (`DamiqDesktop`): sobe o contexto (Flyway migra o banco) → `SincronizarBarragens` → `SincronizarUsuarios` →
`VerificarCompatibilidadeMotor` → `AtualizarConfiguracao` de cada barragem do aparelho (só com o motor disponível) →
`NotificarAlertas.executarPendentes` → abre a janela JavaFX (`AplicativoDamiq.abrir`), que bloqueia até ser fechada.

### Banco (migrações em `infraestrutura/src/main/resources/db/migracao`)

| Migração | Conteúdo |
|---|---|
| V1 | `barragem`, `configuracao` (histórico de versões, uma vigente por barragem) |
| V2 | `processamento`, `medicao` (única por barragem+instrumento+momento), `rejeicao`, `lacuna`, `alerta` |
| V3 | `notificacao`, `alerta.notificacao_id` |
| V4 | `usuario`; recria todas as tabelas com as **colunas de controle**; unicidades viram índices parciais; gatilhos contra exclusão física |
| V5 | Cadastro na `barragem` (campos obrigatórios, `versao_cadastro`), `barragem_grupo`, `barragem_campo` |
| V6 | `barragem_contato` (contatos do PAE; meios em JSON) |
| V7 | `usuario`: barragem, login (único entre ativos), versão do cadastro, hash bcrypt, perfil, e-mail, telefone, cargo, CREA, bloqueio, tentativas, troca obrigatória, último acesso; regras entre colunas em gatilhos (a tabela não é recriada porque todas a referenciam) |
| V8 | `usuario.permissoes_liberadas`; tabela `calculo` (entradas e resultado em JSON no formato do contrato, versão da configuração e do motor) |
| V9 | `emergencia` (uma aberta por barragem), `emergencia_documento` (texto emitido), `emergencia_acionamento` (contato copiado do cadastro, meio, confirmação) |
| V10 | `auditoria` (imutável; só a de teste pode ser apagada) e, em cada tabela, os gatilhos `tg_<tabela>_auditoria_alteracao` (AFTER UPDATE) e `tg_<tabela>_auditoria_exclusao_fisica` (AFTER DELETE) |

Convenções: datas em texto ISO-8601 **UTC** com milissegundos (`2026-09-29T14:00:00.000Z`) + coluna `fuso`
quando o fuso original importa; booleanos INTEGER 0/1; tabelas `STRICT`; valores fixos em TEXT com CHECK.

## 4. Decisões tomadas (não rediscutir sem motivo)

1. **A barragem é o cadastro principal**: todo dado, de cálculo ou de usuário, pertence a uma barragem
   (`barragem_id` ou FK que chega a ela).
2. **Colunas de controle em toda tabela**: `criado_em`, `criado_por`, `atualizado_em`, `atualizado_por`
   (FK para `usuario`; até o login, usuário 1 "sistema"), `excluido_em` (exclusão lógica; quem excluiu fica em
   `atualizado_por`) e `teste` (1 = pode ser apagado fisicamente; **herdado da barragem**). O banco recusa
   `DELETE` de registro com `teste = 0`. Unicidades valem só entre registros não excluídos. Consultas ignoram
   excluídos.
3. **Migrações já mescladas não são alteradas**: mudanças vão numa migração nova (V6…). Tabelas existentes
   que precisem de restrição nova são recriadas (padrão `_novo` + cópia + renomeação, como na V4).
4. **O cadastro de barragens é feito na Central de Configurações**; o Desktop guarda uma **cópia somente
   leitura** (como a configuração de monitoramento). Até a API existir, a publicação é um arquivo local.
5. **Campos obrigatórios do cadastro**: nome, empreendedor, finalidade, município(s), UF, coordenadas, curso
   d'água, tipo do maciço, altura do maciço (fundação à crista, m) e capacidade total (m³).
6. **Campos próprios** seguem um **catálogo padrão na Central** (onde se criam e editam campos); cada barragem
   tem a **sua tabela de grupos**; cada campo indica se é do catálogo (`padrao`).
7. **DTOs do motor escritos à mão** (não gerados): o `resposta.schema.json` da v1.0.1 não descreve `medicoes`,
   `lacunas`, `resumo` nem detalhes de `monitoramento`. Conformidade garantida por testes com o motor real e a
   resposta real gravada (`infraestrutura/src/test/resources/motor/`).
8. **Notificação**: uma notificação aberta por problema (barragem + instrumento + tipo de alerta); novos
   episódios somam ocorrências; mais grave = escalada; reconhecimento (quem, quando, observação) encerra.
9. **Configurações recusadas** vão só para o log (não para o banco).
10. **Importação**: formato longo (uma leitura por linha) com colunas instrumento, tipo, data_hora (ou data +
    hora), valor, unidade; o leitor não valida valores, o motor recusa a linha.
11. **Contatos do PAE vêm do cadastro da Central**, com o nível de resposta a partir do qual cada um é
    acionado. O acionamento é **cumulativo** (fluxograma do PAE, §6.1 e §7.2): verde = equipe técnica →
    coordenador do PAE → empreendedor; amarelo + entidade fiscalizadora; vermelho + Defesa Civil (que alerta a
    população). A ordem da lista é a ordem de acionamento dentro do nível. Falta de papel previsto vira
    **pendência** exibida, não recusa do cadastro. O nível vem da notificação (`nivelResposta`, do motor).
12. **Dois bancos**: a Central tem um servidor com **PostgreSQL**, que guarda tudo de forma consolidada; cada
    aparelho tem um **SQLite** local para trabalhar sem rede. O que o Desktop gera (leituras, rejeições,
    lacunas, alertas, notificações, reconhecimentos) **sincroniza com o servidor** quando há conexão. Ainda não
    implementado; ver §7.
13. **A barragem é o topo da cadeia, inclusive para o usuário**: cada usuário pertence a uma barragem e só vê e
    altera os dados dela. A barragem vem do usuário conectado, **nunca de uma escolha na tela** (não há tela de
    seleção de barragem). Os casos de uso continuam recebendo `BarragemId`; quem o fornece é a sessão (RF-01).
14. **Usuários são cadastrados na Central** pelo administrador; cada aparelho recebe uma cópia e **confere a
    senha localmente** (bcrypt), para funcionar sem rede. Cada usuário pertence a **uma única barragem**
    (`barragem_id`; vazia só no "sistema"). Campos: login, senha_hash, perfil (`ADMINISTRADOR`, `ENGENHEIRO`,
    `TECNICO_CAMPO`), nome, e-mail, telefone, cargo, registro profissional (CREA, obrigatório para engenheiro),
    bloqueado, tentativas, trocar_senha, último acesso. **CPF não é coletado** (LGPD). Usuários e contatos do
    PAE ficam em tabelas separadas. Senha trocada ou bloqueio por tentativas no aparelho valem até a Central
    publicar uma nova versão do usuário.
15. **Permissões ajustadas por usuário**: o perfil dá as permissões padrão (o **administrador tem todas**). No
    cadastro de cada usuário, a Central pode **retirar** qualquer permissão padrão (`permissoes_retiradas`) e
    **liberar** uma permissão *liberável* que o perfil não tem (`permissoes_liberadas`; hoje só
    `EXECUTAR_CALCULOS`, para o técnico). Vale (perfil + liberadas) − retiradas. Ajuste inválido recusa o cadastro
    daquele usuário. O Desktop só lê; não há tela de ajuste no Desktop.
16. **Cálculos de engenharia**: todo cálculo bem-sucedido é gravado (auditoria e laudos); os critérios vêm da
    configuração vigente da barragem (sem ela, padrões do motor); o gráfico é gerado na execução, para ver e
    baixar, e de novo nos relatórios (RF-07).
17. **Emergência do PAE**: `GERIR_EMERGENCIA` (declarar, mudar o nível, encerrar) é padrão do engenheiro e do
    administrador; `REGISTRAR_ACIONAMENTOS` é padrão dos três perfis (quem liga pode ser o técnico em campo). Os
    formulários saem **em nome de quem emitiu** (o usuário conectado), não do coordenador do cadastro. O verde
    também é registrado como emergência, só com a mensagem de notificação; as declarações de início e de
    encerramento são emitidas nos níveis 2 e 3. Uma emergência aberta por barragem. O Desktop não envia nada
    sozinho: registra os acionamentos feitos por telefone, e-mail etc.
18. **Auditoria (RF-12)**: só **alterações e exclusões** são auditadas (a inclusão já fica em `criado_em/por`),
    pelos **gatilhos do SQLite**, para nenhum caminho escapar; o responsável é o `atualizado_por` e o momento, o
    `atualizado_em`. A senha nunca é gravada; `usuario.ultimo_acesso` e `tentativas_falhas` são ignorados. Os
    **eventos de acesso** (entrada, senha errada, login desconhecido, usuário bloqueado, bloqueio, desbloqueio,
    troca de senha, barragem indisponível) também vão para a auditoria, gravados pela aplicação; o login
    desconhecido fica sem usuário e sem barragem (aparece para todas as barragens do aparelho).
    `CONSULTAR_AUDITORIA` é padrão do administrador e **liberável só para o engenheiro** (nunca para o técnico):
    a liberação passou a depender do perfil (`Permissao.liberavelPara`). A auditoria não se altera nem se apaga,
    exceto a dos dados de teste, apagada na limpeza deles.
19. **Sincronização com a Central** (decidido em 02/12/2026; implementação quando a API existir):
    - a **auditoria também vai para o servidor** e continua no aparelho (só linhas novas, nunca alteradas);
    - **UUID em todas as tabelas**: gerado no aparelho nas tabelas que nascem nele; recebido da Central nas que
      são cópia dela. O `id` INTEGER continua como chave local (junções e FKs); o UUID é coluna à parte, única e
      imutável (v7, ordenado pelo tempo), referências enviadas ao servidor vão pelo UUID;
    - **usuário identificado pelo UUID da Central**, não pelo login (o login pode ser renomeado na Central);
    - a Central publica para cada aparelho **só as barragens dele**, com os usuários e contatos delas (LGPD e
      menos dados expostos se o aparelho for perdido). A Central sabe quais são por um **cadastro de aparelhos**
      (cada aparelho com as suas barragens; um aparelho perdido pode ser desativado lá);
    - **dados de teste não sobem** para a Central: ficam no aparelho e somem na limpeza.
20. **Interface: linguagem visual "bancada técnica"** (decidido em 03/12/2026, a partir do briefing de redesign):
    - nada de painel genérico (menu largo + cabeçalho + grade de cartões, selos coloridos, gradientes): linhas finas,
      tabelas técnicas, números em monoespaçada; paleta **Grafite + Turquesa**, tema **escuro por padrão**, claro em
      Configurações (guardado no aparelho);
    - estado sempre com **símbolo e texto** (● normal, ▲ aviso, ◆ alerta, ■ crítico); o **nível do PAE é sempre escrito**
      (o nível 1 é verde e já é emergência, então verde ≠ normal no PAE); a cor de identidade só marca seleção e ação;
    - a barragem continua vindo do usuário (sem seleção na tela); **pontos de análise e vista gráfica da barragem são
      área futura** (dependem de a Central publicar geometria e posição dos instrumentos) e não aparecem;
    - trilho com só os módulos que existem no back (Visão geral, Notificações, Emergência, Cálculos, Auditoria,
      Administração, por permissão) e Configurações no pé; histórico vira aba das telas; o redesign segue em entregas
      separadas (Visão geral primeiro; depois Notificações, Emergência, Cálculos, Auditoria/Administração).

## 5. Como trabalhamos

- **Uma branch por entrega** (`feat/…`, `docs/…`), **PR para a `main`**, merge commit (`gh pr merge --merge
  --delete-branch`) depois do CI verde em Ubuntu **e** Windows.
- **CI** (`.github/workflows/testes.yml`): instala Python 3.13 + motor 1.0.1 e roda `./gradlew build` com
  `DAMIQ_MOTOR_OBRIGATORIO=true`. O job do Windows pode levar alguns minutos.
- **Commits e PRs em português**, com resumo do que entra, testes e o que fica de fora; commits terminam com
  `Co-Authored-By: Claude …`, PRs com `🤖 Generated with [Claude Code]`.
- **Código**: nomes em português, records para valores, validação nos construtores (`Validacao`),
  exceções específicas por porta, Javadoc curto explicando o porquê. Testes: unitários com Mockito ou fakes em
  memória, repositórios contra SQLite temporário (`@TempDir`), integração com o motor real via
  `MotorInstalado.exigir()`; `AutoriaDeTeste` para os repositórios.
- **Telas (JavaFX)**: siga a skill `.claude/skills/desktop-javafx-implementation/SKILL.md` (padrão das telas,
  linguagem visual, protótipo na canvas junto com o app, conferência rodando, documentação); atualize-a quando o
  padrão mudar.
- **Particularidades desta máquina (Windows)**: o git usa o OpenSSH do Windows (`core.sshCommand`) — o
  push por SSH funciona; o `ssh` do Git Bash não. Para ler os PDFs do professor: `pdftotext -layout` (texto
  sai em Latin-1). Ao passar caminhos para o app pelo Git Bash, use `cygpath -m`.
- A apostila do professor tem direito autoral: **não copiar trechos** para o repositório.

## 6. Estado dos requisitos

| Requisito | Situação |
|---|---|
| RF-01 Autenticação e perfis | **Back pronto**: cópia dos usuários da Central, entrada com bcrypt, bloqueio, troca de senha, sessão na barragem do usuário, permissões por perfil, conferidas em todos os casos de uso chamados pela interface. **Telas Entrar e Trocar senha prontas**; menu por permissão |
| RF-02 Barragens | **Cópia do cadastro da Central** pronta (#10), com contatos do PAE (#12). Faltam estruturas, ZAS, instrumentos detalhados |
| RF-03 Medições | Processamento (#6) e importação CSV/XLSX (#7) prontos, **importação pela tela do painel**. Falta digitação (tela) e exclusão de medição |
| RF-04 Cálculos | **Back pronto**: `processar_lote`, catálogo e execução dos 32 cálculos, com histórico por barragem e gráfico para baixar. Falta a tela |
| RF-05 Monitoramento/histórico | **Consultas prontas**: situação atual da barragem, série de um instrumento por período e histórico de alertas. Situação e série já aparecem no painel; falta a tela do histórico de alertas |
| RF-06 Alertas e notificações | **Back pronto**: notificação no app, quem acionar por nível do PAE, declaração da emergência com os formulários do PAE e registro dos acionamentos e confirmações. Falta a tela e o envio automático (e-mail/SMS), se exigido |
| RF-07 Relatórios PDF | Não iniciado (OpenPDF; motor gera gráficos com `opcoes.graficos`) |
| RF-08 Incidentes | **Parcial**: emergências do PAE registradas do início ao encerramento, com documentos e acionamentos. Falta o relatório de encerramento (art. 32, com o RF-07) e incidentes fora do PAE, se houver |
| RF-09 Dashboard | **Parcial**: Visão geral com nível de resposta do PAE, estado da barragem e dos dados, notificações abertas por severidade (e a lista em "Requer atenção"), último processamento, emergência aberta, instrumentos com a última leitura e o estado, série do instrumento (7/30/90 dias) com limites e leituras em alerta, últimos cálculos. Falta a atualização em tempo real (`NotificacaoEmitida`) e o histórico de alertas |
| RF-10 Exportação CSV/XLSX | Não iniciado |
| RF-11 Backup/restauração | Não iniciado |
| RF-12 Logs e auditoria | **Back pronto**: tabela de auditoria (alterações e exclusões com antes → depois, eventos de acesso) e consulta. Falta a tela e o envio ao servidor da Central |
| RF-13 UAT | Base pronta: barragem de teste e `LimparDadosTeste` |

## 7. Pendências e pontos em aberto

**Dependem de terceiros**
- **Formulário oficial da SEMAD (IN 01/2020) e do SNISB**: para completar o catálogo e definir obrigatórios.
- **API da Central**: hoje configuração e cadastro vêm de arquivos locais (`FonteConfiguracaoArquivo`,
  `FonteCadastroBarragensArquivo`); trocar por clientes REST quando existir.
- **Sincronização com o servidor da Central (PostgreSQL)**: regras na decisão 19; fila de envio local;
  migração nova com o UUID em todas as tabelas (os ids INTEGER de cada aparelho colidem no servidor);
  reenvio seguro pela unicidade de `medicao` (barragem + instrumento + momento); **em aberto** a regra de
  conflito quando dois aparelhos alteram a mesma notificação.
- **Banco criptografado**: o documento de requisitos fala em "Local Encrypted DB"; se exigido, trocar o driver
  por SQLCipher (`sqlite-jdbc-crypt`) sem mudar o esquema. Contatos (LGPD) reforçam a questão.
- **Telas restantes (`ui/`)**: notificações, emergência do PAE, cálculos, auditoria e administração; avisos em tempo real
  pela `NotificacaoEmitida`; revisão do layout pelo Pedro (o CSS atual é um padrão simples).
- **Issue no motor**: completar o `resposta.schema.json` (campos de `processar_lote` ausentes).
- Empacotamento do motor no instalador (issue #14 do motor).

**Técnicas**
- O seletor de arquivos da importação é a janela nativa do sistema: os testes automáticos cobrem os modelos das
  telas, não a janela (o CI do Ubuntu não tem tela).
- A janela JavaFX roda pelo classpath (aviso "Unsupported JavaFX configuration" no log); o instalador pode passar a
  usar o module path.
- `historico-por-instrumento` fixo (48): ler `anomalia.janela_leituras`/`sensor_travado.leituras_consecutivas`
  da configuração.
- Versão do motor não é gravada no processamento (já é gravada nos cálculos, `calculo.versao_motor`).
- Imagens dos gráficos dos cálculos ficam no aparelho (`graficos/calculos`); a cópia de segurança (RF-11) precisa incluí-las.
- Número da linha do arquivo importado não é gravado em `rejeicao`.
- Excluir medição pela tela: decidir o efeito sobre alertas/notificações já gerados.
- Retirar do aparelho uma barragem de teste inteira (com cadastro e usuários) depende de a Central
  despublicá-la; o `LimparDadosTeste` só apaga os dados gerados no aparelho.
- Tarefas automáticas (inicialização, `NotificarAlertas` disparado pelo processamento) não passam pelo
  `ControleAcesso`: rodam em nome do usuário conectado ou do "sistema".
- Senha trocada no aparelho não vai para a Central (depende da sincronização).
- Chave do usuário é o `login`; passa a ser o UUID da Central com a sincronização (decisão 19).
- Histórico das versões do cadastro de barragens não é guardado como tal; a auditoria guarda cada campo alterado.
- Auditoria: a exclusão física (só de teste) fica em nome do "sistema", porque o banco não sabe quem apagou; a
  auditoria ainda não vai para o servidor da Central (depende da sincronização) e cresce sem limite no aparelho.
- Alterações de `bloqueado`, `senha_hash` e `trocar_senha` feitas por fora dos casos de uso de acesso (sem nova
  `versao_cadastro`) não geram linha de alteração; hoje só esses casos de uso as fazem.

## 8. Próximos passos sugeridos

1. **Próximas telas** (notificações com reconhecimento e quem acionar, emergência do PAE) e avisos em tempo real no painel.
2. **Sincronização com o servidor da Central** (decisão 12), quando a API existir, inclusive da auditoria.
3. **Relatórios PDF** (RF-07, inclusive o relatório de encerramento de emergência) e **exportação** (RF-10).
4. **Cópia de segurança e restauração** (RF-11).
