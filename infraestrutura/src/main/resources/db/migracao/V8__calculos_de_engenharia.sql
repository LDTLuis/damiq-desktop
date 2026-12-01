-- Cálculos de engenharia sob demanda (RF-04) e permissões ajustadas por usuário (RF-01).

-- Ajustes das permissões do usuário feitos na Central em relação ao perfil, separadas por vírgula:
-- permissoes_liberadas = dadas a mais (só as liberáveis, ex.: EXECUTAR_CALCULOS para um técnico de campo);
-- permissoes_retiradas = padrão do perfil que este usuário não tem. Vazio = só as do perfil. A tabela usuario não
-- é recriada porque todas as outras a referenciam (como na V7).
ALTER TABLE usuario ADD COLUMN permissoes_liberadas TEXT NOT NULL DEFAULT '';
ALTER TABLE usuario ADD COLUMN permissoes_retiradas TEXT NOT NULL DEFAULT '';

-- Cada cálculo executado com sucesso na barragem, para auditoria (RF-12) e para os laudos (RF-07).
-- calculo: identificador do cálculo no motor (ex.: percolacao.piping). entradas: o que o usuário digitou, em JSON
-- no formato do contrato (número ou {"valor", "unidade"}; tabelas como lista de linhas). resultado: a resposta
-- do motor em JSON (entradas convertidas, resultados, memória de cálculo e gráficos). versao_configuracao: a
-- configuração vigente enviada ao motor, de onde vêm os critérios (nula se a barragem não tinha configuração e
-- valeram os padrões do motor).
CREATE TABLE calculo (
    id                  INTEGER PRIMARY KEY,
    barragem_id         TEXT    NOT NULL REFERENCES barragem (id),
    calculo             TEXT    NOT NULL,
    titulo              TEXT    NOT NULL,
    status              TEXT    NOT NULL CHECK (status IN ('OK', 'AVISO', 'ALERTA', 'CRITICO')),
    entradas            TEXT    NOT NULL,
    resultado           TEXT    NOT NULL,
    versao_configuracao TEXT,
    versao_motor        TEXT    NOT NULL,
    executado_em        TEXT    NOT NULL,
    criado_em           TEXT    NOT NULL,
    criado_por          INTEGER NOT NULL REFERENCES usuario (id),
    atualizado_em       TEXT    NOT NULL,
    atualizado_por      INTEGER NOT NULL REFERENCES usuario (id),
    excluido_em         TEXT,
    teste               INTEGER NOT NULL DEFAULT 0 CHECK (teste IN (0, 1))
) STRICT;

CREATE INDEX ix_calculo_barragem ON calculo (barragem_id, executado_em);

CREATE TRIGGER tg_calculo_exclusao_fisica BEFORE DELETE ON calculo WHEN OLD.teste = 0
BEGIN SELECT RAISE(ABORT, 'calculo: registro real não pode ser apagado; use a exclusão lógica (excluido_em)'); END;
