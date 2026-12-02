-- Emergência do PAE (RF-06/RF-08, PAE cap. 11): declaração, mudanças de nível, encerramento, os formulários
-- emitidos e o registro de quem foi acionado e se confirmou o recebimento (art. 28: registros das atividades).
-- Quem declarou, emitiu ou acionou é o criado_por de cada registro; a marcação de teste vem da barragem.

-- nivel: 1 verde, 2 amarelo, 3 vermelho. descricao: situação e causa (atualizada a cada mudança de nível).
-- medidas: medidas adotadas (nula = texto padrão do PAE). proxima_comunicacao_em: prazo prometido na última
-- mensagem de notificação. Há no máximo uma emergência aberta (encerrada_em nula) por barragem.
CREATE TABLE emergencia (
    id                      INTEGER PRIMARY KEY,
    barragem_id             TEXT    NOT NULL REFERENCES barragem (id),
    nivel                   INTEGER NOT NULL CHECK (nivel BETWEEN 1 AND 3),
    descricao               TEXT    NOT NULL,
    medidas                 TEXT,
    notificacao_id          INTEGER REFERENCES notificacao (id),
    iniciada_em             TEXT    NOT NULL,
    proxima_comunicacao_em  TEXT,
    encerrada_em            TEXT,
    encerrada_por           INTEGER REFERENCES usuario (id),
    observacao_encerramento TEXT,
    criado_em               TEXT    NOT NULL,
    criado_por              INTEGER NOT NULL REFERENCES usuario (id),
    atualizado_em           TEXT    NOT NULL,
    atualizado_por          INTEGER NOT NULL REFERENCES usuario (id),
    excluido_em             TEXT,
    teste                   INTEGER NOT NULL DEFAULT 0 CHECK (teste IN (0, 1)),
    CHECK ((encerrada_em IS NULL) = (encerrada_por IS NULL))
) STRICT;

CREATE UNIQUE INDEX ux_emergencia_aberta ON emergencia (barragem_id)
    WHERE encerrada_em IS NULL AND excluido_em IS NULL;

-- Formulários emitidos, com o texto exatamente como saiu (em nome de quem emitiu, o criado_por).
CREATE TABLE emergencia_documento (
    id             INTEGER PRIMARY KEY,
    emergencia_id  INTEGER NOT NULL REFERENCES emergencia (id),
    tipo           TEXT    NOT NULL CHECK (tipo IN ('DECLARACAO_INICIO', 'MENSAGEM_NOTIFICACAO',
                                                    'DECLARACAO_ENCERRAMENTO')),
    nivel          INTEGER NOT NULL CHECK (nivel BETWEEN 1 AND 3),
    emitido_em     TEXT    NOT NULL,
    texto          TEXT    NOT NULL,
    criado_em      TEXT    NOT NULL,
    criado_por     INTEGER NOT NULL REFERENCES usuario (id),
    atualizado_em  TEXT    NOT NULL,
    atualizado_por INTEGER NOT NULL REFERENCES usuario (id),
    excluido_em    TEXT,
    teste          INTEGER NOT NULL DEFAULT 0 CHECK (teste IN (0, 1))
) STRICT;

-- Contatos do PAE acionados. O contato é copiado do cadastro no momento do acionamento (contato = chave; entidade,
-- responsável e papel como estavam). meio: como foi acionado (texto livre). confirmado_por: usuário que registrou
-- a confirmação; quem_confirmou: nome de quem, do lado do contato, confirmou.
CREATE TABLE emergencia_acionamento (
    id                     INTEGER PRIMARY KEY,
    emergencia_id          INTEGER NOT NULL REFERENCES emergencia (id),
    contato                TEXT    NOT NULL,
    entidade               TEXT    NOT NULL,
    responsavel            TEXT,
    papel                  TEXT    NOT NULL CHECK (papel IN ('EQUIPE_TECNICA', 'COORDENADOR_PAE', 'EMPREENDEDOR',
                                       'ENTIDADE_FISCALIZADORA', 'DEFESA_CIVIL', 'CONSULTOR_EXTERNO', 'OUTRO')),
    nivel                  INTEGER NOT NULL CHECK (nivel BETWEEN 1 AND 3),
    meio                   TEXT,
    acionado_em            TEXT    NOT NULL,
    observacao             TEXT,
    confirmado_em          TEXT,
    confirmado_por         INTEGER REFERENCES usuario (id),
    quem_confirmou         TEXT,
    observacao_confirmacao TEXT,
    criado_em              TEXT    NOT NULL,
    criado_por             INTEGER NOT NULL REFERENCES usuario (id),
    atualizado_em          TEXT    NOT NULL,
    atualizado_por         INTEGER NOT NULL REFERENCES usuario (id),
    excluido_em            TEXT,
    teste                  INTEGER NOT NULL DEFAULT 0 CHECK (teste IN (0, 1)),
    CHECK ((confirmado_em IS NULL) = (confirmado_por IS NULL))
) STRICT;

CREATE INDEX ix_emergencia_barragem ON emergencia (barragem_id, iniciada_em);
CREATE INDEX ix_emergencia_documento ON emergencia_documento (emergencia_id);
CREATE INDEX ix_emergencia_acionamento ON emergencia_acionamento (emergencia_id);

CREATE TRIGGER tg_emergencia_exclusao_fisica BEFORE DELETE ON emergencia WHEN OLD.teste = 0
BEGIN SELECT RAISE(ABORT, 'emergencia: registro real não pode ser apagado; use a exclusão lógica (excluido_em)'); END;
CREATE TRIGGER tg_emergencia_documento_exclusao_fisica BEFORE DELETE ON emergencia_documento WHEN OLD.teste = 0
BEGIN SELECT RAISE(ABORT, 'emergencia_documento: registro real não pode ser apagado; use a exclusão lógica (excluido_em)'); END;
CREATE TRIGGER tg_emergencia_acionamento_exclusao_fisica BEFORE DELETE ON emergencia_acionamento WHEN OLD.teste = 0
BEGIN SELECT RAISE(ABORT, 'emergencia_acionamento: registro real não pode ser apagado; use a exclusão lógica (excluido_em)'); END;
