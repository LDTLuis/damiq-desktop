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
| Entrar e Trocar senha (`acesso`) | `EntrarControlador`/`Modelo`, `TrocarSenhaControlador`/`Modelo`, `entrar.fxml`, `trocar-senha.fxml` | pronta |
| Janela principal (`principal`) | `PrincipalControlador`/`Modelo`, `ItemMenu`, `principal.fxml` | pronta; só o Painel ativo no menu |
| Painel (`painel`) | `PainelControlador`/`Modelo`, `LinhaInstrumento`, `PontoGrafico`, `LimiteGrafico`, `ResumoImportacao`, `painel.fxml` | pronto, com importação de leituras |
| Demais (`notificacao`, `emergencia`, `calculo`, `auditoria`, `administracao`) | — | aparecem desativadas no menu |

Peças comuns (`comum`): `Navegador` (troca de telas), `SegundoPlano` (casos de uso em `Task`, resultado na thread
da tela), `Mensagens`/`Mensagem` (exceção → texto do catálogo), `Formatos` (datas no fuso America/Sao_Paulo,
números, rótulos), `Avisos` (diálogos) e `AplicativoDamiq`. Estilo em `estilos/damiq.css`, padrão e simples, para
ser revisto pelo front.

Testes: modelos das telas e `Mensagens`/`Formatos` com JUnit em `ui/src/test`, sem abrir janela (o CI do Ubuntu
não tem tela). Para ver as telas com dados, use [`docs/demonstracao`](../docs/demonstracao/README.md).
