# Dados de demonstração

Dados para apresentar o DAMIQ Desktop sem mexer nos dados reais: entrar no sistema, ver o painel da barragem,
importar um CSV de leituras e ver o alerta e as notificações aparecerem. Nada desta pasta entra no aplicativo
instalado; tudo é fictício, e a barragem é de **teste** (`teste = true`), então os dados gerados podem ser apagados.

| Arquivo | Conteúdo |
|---|---|
| `dados/cadastro/barragens.json` | Barragem `barragem-demo` ("Barragem de Demonstração"), de teste, com três contatos do PAE |
| `dados/cadastro/usuarios.json` | `admin.demo` (administrador), `eng.demo` (engenheira) e `tecnico.demo` (técnico, com troca de senha obrigatória) |
| `dados/configuracoes/barragem-demo.json` | Configuração de monitoramento: PZ-01 (pressão; aviso 180, alerta 215, crítico 260 kPa), NV-01 (nível) e MS-01 (deslocamento) |
| `leituras/1-historico-normal.csv` | 108 leituras de 22/11 a 30/11/2026, a cada 6 h, todas normais |
| `leituras/2-subida-pressao-alerta.csv` | 24 leituras de 01/12 a 02/12/2026: a pressão do PZ-01 sobe de 168 a 226 kPa e passa do limite de alerta; a linha 12 tem "sem leitura" e é recusada |

**Senha dos três usuários: `Demo2026damiq`** (hash bcrypt no `usuarios.json`). O técnico troca a senha no primeiro
acesso; a senha nova vale só nesta pasta de dados.

## Como rodar

Na raiz do repositório, com o motor instalado em `.motor` (seção 2 do `docs/estado-do-projeto.md`), no Git Bash:

```bash
./gradlew :inicializacao:installDist

# pasta temporária com uma cópia dos dados (apague-a para recomeçar do zero)
DEMO=$(cygpath -m "$TEMP")/damiq-demo
rm -rf "$DEMO" && cp -r docs/demonstracao/dados "$DEMO"

JAVA_OPTS="-Ddamiq.dados.diretorio=$DEMO -Ddamiq.motor.python=$(pwd -W)/.motor/Scripts/python.exe" \
  inicializacao/build/install/inicializacao/bin/inicializacao
```

No Linux, use `DEMO=/tmp/damiq-demo` e `.motor/bin/python`. Ao iniciar, o aplicativo cria o banco na pasta,
copia a barragem e os usuários, valida a configuração no motor e só então abre a janela.

## Roteiro da apresentação

1. **Entrar** como `eng.demo`. Se quiser mostrar a recusa, erre a senha antes: aparece "Login ou senha incorretos"
   (cinco erros seguidos bloqueiam o usuário).
2. **Janela principal:** a barra de contexto mostra a barragem (com TESTE), o nível do PAE escrito e o menu da
   usuária (Trocar senha, Sair). O trilho mostra Visão geral, Notificações, Emergência e Cálculos, com
   Configurações no pé; só Visão geral e Configurações funcionam nesta entrega. A barra de status mostra o motor.
3. **Visão geral vazia:** "Sem processamento" e "– Sem dados".
4. **Importar leituras** → `leituras/1-historico-normal.csv`. Resumo: "Importação concluída: 108 leituras
   gravadas, 0 recusadas e 0 já registradas". A Visão geral passa a "Nível 0 – normal", com os três instrumentos
   normais. Clique num instrumento para ver a série dos últimos 30 dias (o seletor também oferece 7 e 90 dias).
5. **Importar leituras** → `leituras/2-subida-pressao-alerta.csv`. Resumo: "24 leituras gravadas, 1 recusada e 0
   já registradas", com os alertas gerados e a recusa "Linha 12 — Valor não numérico: 'sem leitura'". A barra de
   contexto passa a "PAE NÍVEL 2 – AMARELO", o estado a "◆ Alerta", e "Requer atenção" (à direita) lista o alerta
   de limite e o aviso de anomalia. O PZ-01 fica selecionado, e o gráfico mostra o limite de alerta (215 kPa) e as
   leituras em alerta (◆). O painel "Requer atenção" recolhe pela seta, liberando a largura para o gráfico.
6. Importar o mesmo arquivo de novo: "0 leituras gravadas, 1 recusada e 24 já registradas", sem notificação nova.
7. **Configurações** (engrenagem no pé do trilho) › Aparência: troque para o tema claro e volte ao escuro.
8. **Sair** (menu da usuária) e entrar como `admin.demo`: o trilho ganha Auditoria e Administração. Como
   `tecnico.demo`, a tela Trocar senha abre primeiro, e o trilho não tem Cálculos.

As datas das leituras são de 22/11 a 02/12/2026. Depois de 22/12/2026, a primeira série sai da janela de 30 dias:
escolha 90 dias no seletor. Leituras com data futura são recusadas pelo motor.
