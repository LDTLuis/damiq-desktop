-- Auditoria (RF-12): nenhum dado pode ser alterado ou apagado sem o registro do responsável, do momento e do valor
-- anterior. Cada tabela ganha gatilhos que gravam, a cada UPDATE (inclusive a exclusão lógica e a restauração) e a
-- cada DELETE físico (só existe para dados de teste), uma linha em `auditoria` com os campos que mudaram (antes e
-- depois). A inclusão não é auditada: o próprio registro guarda criado_em e criado_por.
--
-- Colunas:
--   barragem_id  barragem do registro auditado (sem chave estrangeira: a auditoria não pode impedir operações);
--                nula na tentativa de entrada com login desconhecido e nos registros do usuário "sistema"
--   tabela       tabela do registro auditado ('usuario' nos eventos de acesso)
--   registro     id do registro auditado, em texto (o id da barragem é texto); nulo para login desconhecido
--   operacao     ALTERACAO, EXCLUSAO (lógica), RESTAURACAO (excluido_em volta a nulo), EXCLUSAO_FISICA (teste)
--                ou ACESSO (evento do controle de acesso, gravado pela aplicação)
--   evento       só em ACESSO: ENTRADA, SENHA_INCORRETA, LOGIN_DESCONHECIDO, USUARIO_BLOQUEADO (tentativa de
--                usuário já bloqueado), BLOQUEIO (atingiu o limite), BARRAGEM_INDISPONIVEL, DESBLOQUEIO, TROCA_SENHA
--   alteracoes   JSON {"campo": {"antes": ..., "depois": ...}} só dos campos que mudaram; na exclusão física, o
--                registro inteiro em "antes". A senha nunca é gravada ("(oculta)" → "(alterada)")
--   login        login digitado (eventos de acesso)
--   criado_em    momento da alteração (o atualizado_em gravado pela aplicação; o relógio do banco se ele não mudou)
--   criado_por   responsável (o atualizado_por do registro; 1 = "sistema" na exclusão física e nos eventos sem
--                ninguém conectado)
--   teste        herdado do registro auditado: a limpeza dos dados de teste apaga também a auditoria deles
--
-- Campos ignorados: atualizado_em/atualizado_por (já são o momento e o responsável), usuario.ultimo_acesso e
-- usuario.tentativas_falhas (mudam a cada entrada). As mudanças de bloqueado, senha_hash e trocar_senha feitas no
-- próprio aparelho (bloqueio por tentativas, desbloqueio, troca de senha) entram como eventos de ACESSO, gravados
-- pela aplicação; quando vêm do cadastro da Central (nova versao_cadastro), entram na ALTERACAO do usuário.

CREATE TABLE auditoria (
    id             INTEGER PRIMARY KEY,
    barragem_id    TEXT,
    tabela         TEXT    NOT NULL,
    registro       TEXT,
    operacao       TEXT    NOT NULL CHECK (operacao IN ('ALTERACAO', 'EXCLUSAO', 'RESTAURACAO', 'EXCLUSAO_FISICA',
                                                        'ACESSO')),
    evento         TEXT    CHECK (evento IN ('ENTRADA', 'SENHA_INCORRETA', 'LOGIN_DESCONHECIDO', 'USUARIO_BLOQUEADO',
                                             'BLOQUEIO', 'BARRAGEM_INDISPONIVEL', 'DESBLOQUEIO', 'TROCA_SENHA')),
    alteracoes     TEXT    CHECK (alteracoes IS NULL OR json_valid(alteracoes)),
    login          TEXT,
    criado_em      TEXT    NOT NULL,
    criado_por     INTEGER NOT NULL REFERENCES usuario (id),
    atualizado_em  TEXT    NOT NULL,
    atualizado_por INTEGER NOT NULL REFERENCES usuario (id),
    excluido_em    TEXT,
    teste          INTEGER NOT NULL DEFAULT 0 CHECK (teste IN (0, 1)),
    CHECK ((operacao = 'ACESSO') = (evento IS NOT NULL)),
    CHECK (excluido_em IS NULL)
) STRICT;

CREATE INDEX ix_auditoria_barragem ON auditoria (barragem_id, criado_em);
CREATE INDEX ix_auditoria_registro ON auditoria (tabela, registro, criado_em);

-- A auditoria não se altera; só a de dados de teste pode ser apagada (limpeza dos dados de teste).
CREATE TRIGGER tg_auditoria_alteracao BEFORE UPDATE ON auditoria
BEGIN SELECT RAISE(ABORT, 'auditoria: registro de auditoria não pode ser alterado'); END;
CREATE TRIGGER tg_auditoria_exclusao_fisica BEFORE DELETE ON auditoria WHEN OLD.teste = 0
BEGIN SELECT RAISE(ABORT, 'auditoria: registro real não pode ser apagado'); END;

-- alerta
CREATE TRIGGER tg_alerta_auditoria_alteracao AFTER UPDATE ON alerta
WHEN OLD.id IS NOT NEW.id
    OR OLD.processamento_id IS NOT NEW.processamento_id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.notificacao_id IS NOT NEW.notificacao_id
    OR OLD.instrumento IS NOT NEW.instrumento
    OR OLD.tipo IS NOT NEW.tipo
    OR OLD.categoria IS NOT NEW.categoria
    OR OLD.severidade IS NOT NEW.severidade
    OR OLD.inicio IS NOT NEW.inicio
    OR OLD.fim IS NOT NEW.fim
    OR OLD.fuso IS NOT NEW.fuso
    OR OLD.leituras IS NOT NEW.leituras
    OR OLD.valor_extremo IS NOT NEW.valor_extremo
    OR OLD.unidade IS NOT NEW.unidade
    OR OLD.limite IS NOT NEW.limite
    OR OLD.direcao IS NOT NEW.direcao
    OR OLD.leitura_suspeita IS NOT NEW.leitura_suspeita
    OR OLD.mensagem IS NOT NEW.mensagem
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'alerta', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'processamento_id' AS campo, json_object('antes', OLD.processamento_id, 'depois', NEW.processamento_id) AS valor WHERE OLD.processamento_id IS NOT NEW.processamento_id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'notificacao_id' AS campo, json_object('antes', OLD.notificacao_id, 'depois', NEW.notificacao_id) AS valor WHERE OLD.notificacao_id IS NOT NEW.notificacao_id
            UNION ALL
            SELECT 'instrumento' AS campo, json_object('antes', OLD.instrumento, 'depois', NEW.instrumento) AS valor WHERE OLD.instrumento IS NOT NEW.instrumento
            UNION ALL
            SELECT 'tipo' AS campo, json_object('antes', OLD.tipo, 'depois', NEW.tipo) AS valor WHERE OLD.tipo IS NOT NEW.tipo
            UNION ALL
            SELECT 'categoria' AS campo, json_object('antes', OLD.categoria, 'depois', NEW.categoria) AS valor WHERE OLD.categoria IS NOT NEW.categoria
            UNION ALL
            SELECT 'severidade' AS campo, json_object('antes', OLD.severidade, 'depois', NEW.severidade) AS valor WHERE OLD.severidade IS NOT NEW.severidade
            UNION ALL
            SELECT 'inicio' AS campo, json_object('antes', OLD.inicio, 'depois', NEW.inicio) AS valor WHERE OLD.inicio IS NOT NEW.inicio
            UNION ALL
            SELECT 'fim' AS campo, json_object('antes', OLD.fim, 'depois', NEW.fim) AS valor WHERE OLD.fim IS NOT NEW.fim
            UNION ALL
            SELECT 'fuso' AS campo, json_object('antes', OLD.fuso, 'depois', NEW.fuso) AS valor WHERE OLD.fuso IS NOT NEW.fuso
            UNION ALL
            SELECT 'leituras' AS campo, json_object('antes', OLD.leituras, 'depois', NEW.leituras) AS valor WHERE OLD.leituras IS NOT NEW.leituras
            UNION ALL
            SELECT 'valor_extremo' AS campo, json_object('antes', OLD.valor_extremo, 'depois', NEW.valor_extremo) AS valor WHERE OLD.valor_extremo IS NOT NEW.valor_extremo
            UNION ALL
            SELECT 'unidade' AS campo, json_object('antes', OLD.unidade, 'depois', NEW.unidade) AS valor WHERE OLD.unidade IS NOT NEW.unidade
            UNION ALL
            SELECT 'limite' AS campo, json_object('antes', OLD.limite, 'depois', NEW.limite) AS valor WHERE OLD.limite IS NOT NEW.limite
            UNION ALL
            SELECT 'direcao' AS campo, json_object('antes', OLD.direcao, 'depois', NEW.direcao) AS valor WHERE OLD.direcao IS NOT NEW.direcao
            UNION ALL
            SELECT 'leitura_suspeita' AS campo, json_object('antes', OLD.leitura_suspeita, 'depois', NEW.leitura_suspeita) AS valor WHERE OLD.leitura_suspeita IS NOT NEW.leitura_suspeita
            UNION ALL
            SELECT 'mensagem' AS campo, json_object('antes', OLD.mensagem, 'depois', NEW.mensagem) AS valor WHERE OLD.mensagem IS NOT NEW.mensagem
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_alerta_auditoria_exclusao_fisica AFTER DELETE ON alerta
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'alerta', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'processamento_id', json_object('antes', OLD.processamento_id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL),
            'notificacao_id', json_object('antes', OLD.notificacao_id, 'depois', NULL), 'instrumento', json_object('antes', OLD.instrumento, 'depois', NULL), 'tipo', json_object('antes', OLD.tipo, 'depois', NULL),
            'categoria', json_object('antes', OLD.categoria, 'depois', NULL), 'severidade', json_object('antes', OLD.severidade, 'depois', NULL), 'inicio', json_object('antes', OLD.inicio, 'depois', NULL),
            'fim', json_object('antes', OLD.fim, 'depois', NULL), 'fuso', json_object('antes', OLD.fuso, 'depois', NULL), 'leituras', json_object('antes', OLD.leituras, 'depois', NULL),
            'valor_extremo', json_object('antes', OLD.valor_extremo, 'depois', NULL), 'unidade', json_object('antes', OLD.unidade, 'depois', NULL), 'limite', json_object('antes', OLD.limite, 'depois', NULL),
            'direcao', json_object('antes', OLD.direcao, 'depois', NULL), 'leitura_suspeita', json_object('antes', OLD.leitura_suspeita, 'depois', NULL), 'mensagem', json_object('antes', OLD.mensagem, 'depois', NULL),
            'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL),
            'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- barragem
CREATE TRIGGER tg_barragem_auditoria_alteracao AFTER UPDATE ON barragem
WHEN OLD.id IS NOT NEW.id
    OR OLD.nome IS NOT NEW.nome
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
    OR OLD.versao_cadastro IS NOT NEW.versao_cadastro
    OR OLD.empreendedor IS NOT NEW.empreendedor
    OR OLD.finalidade IS NOT NEW.finalidade
    OR OLD.municipios IS NOT NEW.municipios
    OR OLD.uf IS NOT NEW.uf
    OR OLD.latitude IS NOT NEW.latitude
    OR OLD.longitude IS NOT NEW.longitude
    OR OLD.curso_dagua IS NOT NEW.curso_dagua
    OR OLD.tipo_macico IS NOT NEW.tipo_macico
    OR OLD.altura_macico_m IS NOT NEW.altura_macico_m
    OR OLD.capacidade_total_m3 IS NOT NEW.capacidade_total_m3
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'barragem', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'nome' AS campo, json_object('antes', OLD.nome, 'depois', NEW.nome) AS valor WHERE OLD.nome IS NOT NEW.nome
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste
            UNION ALL
            SELECT 'versao_cadastro' AS campo, json_object('antes', OLD.versao_cadastro, 'depois', NEW.versao_cadastro) AS valor WHERE OLD.versao_cadastro IS NOT NEW.versao_cadastro
            UNION ALL
            SELECT 'empreendedor' AS campo, json_object('antes', OLD.empreendedor, 'depois', NEW.empreendedor) AS valor WHERE OLD.empreendedor IS NOT NEW.empreendedor
            UNION ALL
            SELECT 'finalidade' AS campo, json_object('antes', OLD.finalidade, 'depois', NEW.finalidade) AS valor WHERE OLD.finalidade IS NOT NEW.finalidade
            UNION ALL
            SELECT 'municipios' AS campo, json_object('antes', OLD.municipios, 'depois', NEW.municipios) AS valor WHERE OLD.municipios IS NOT NEW.municipios
            UNION ALL
            SELECT 'uf' AS campo, json_object('antes', OLD.uf, 'depois', NEW.uf) AS valor WHERE OLD.uf IS NOT NEW.uf
            UNION ALL
            SELECT 'latitude' AS campo, json_object('antes', OLD.latitude, 'depois', NEW.latitude) AS valor WHERE OLD.latitude IS NOT NEW.latitude
            UNION ALL
            SELECT 'longitude' AS campo, json_object('antes', OLD.longitude, 'depois', NEW.longitude) AS valor WHERE OLD.longitude IS NOT NEW.longitude
            UNION ALL
            SELECT 'curso_dagua' AS campo, json_object('antes', OLD.curso_dagua, 'depois', NEW.curso_dagua) AS valor WHERE OLD.curso_dagua IS NOT NEW.curso_dagua
            UNION ALL
            SELECT 'tipo_macico' AS campo, json_object('antes', OLD.tipo_macico, 'depois', NEW.tipo_macico) AS valor WHERE OLD.tipo_macico IS NOT NEW.tipo_macico
            UNION ALL
            SELECT 'altura_macico_m' AS campo, json_object('antes', OLD.altura_macico_m, 'depois', NEW.altura_macico_m) AS valor WHERE OLD.altura_macico_m IS NOT NEW.altura_macico_m
            UNION ALL
            SELECT 'capacidade_total_m3' AS campo, json_object('antes', OLD.capacidade_total_m3, 'depois', NEW.capacidade_total_m3) AS valor WHERE OLD.capacidade_total_m3 IS NOT NEW.capacidade_total_m3)) AS alteracoes);
END;
CREATE TRIGGER tg_barragem_auditoria_exclusao_fisica AFTER DELETE ON barragem
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.id, 'barragem', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'nome', json_object('antes', OLD.nome, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL),
            'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL),
            'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL), 'versao_cadastro', json_object('antes', OLD.versao_cadastro, 'depois', NULL),
            'empreendedor', json_object('antes', OLD.empreendedor, 'depois', NULL), 'finalidade', json_object('antes', OLD.finalidade, 'depois', NULL), 'municipios', json_object('antes', OLD.municipios, 'depois', NULL),
            'uf', json_object('antes', OLD.uf, 'depois', NULL), 'latitude', json_object('antes', OLD.latitude, 'depois', NULL), 'longitude', json_object('antes', OLD.longitude, 'depois', NULL),
            'curso_dagua', json_object('antes', OLD.curso_dagua, 'depois', NULL), 'tipo_macico', json_object('antes', OLD.tipo_macico, 'depois', NULL), 'altura_macico_m', json_object('antes', OLD.altura_macico_m, 'depois', NULL),
            'capacidade_total_m3', json_object('antes', OLD.capacidade_total_m3, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- barragem_campo
CREATE TRIGGER tg_barragem_campo_auditoria_alteracao AFTER UPDATE ON barragem_campo
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.grupo_id IS NOT NEW.grupo_id
    OR OLD.chave IS NOT NEW.chave
    OR OLD.rotulo IS NOT NEW.rotulo
    OR OLD.tipo IS NOT NEW.tipo
    OR OLD.valor IS NOT NEW.valor
    OR OLD.unidade IS NOT NEW.unidade
    OR OLD.padrao IS NOT NEW.padrao
    OR OLD.ordem IS NOT NEW.ordem
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'barragem_campo', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'grupo_id' AS campo, json_object('antes', OLD.grupo_id, 'depois', NEW.grupo_id) AS valor WHERE OLD.grupo_id IS NOT NEW.grupo_id
            UNION ALL
            SELECT 'chave' AS campo, json_object('antes', OLD.chave, 'depois', NEW.chave) AS valor WHERE OLD.chave IS NOT NEW.chave
            UNION ALL
            SELECT 'rotulo' AS campo, json_object('antes', OLD.rotulo, 'depois', NEW.rotulo) AS valor WHERE OLD.rotulo IS NOT NEW.rotulo
            UNION ALL
            SELECT 'tipo' AS campo, json_object('antes', OLD.tipo, 'depois', NEW.tipo) AS valor WHERE OLD.tipo IS NOT NEW.tipo
            UNION ALL
            SELECT 'valor' AS campo, json_object('antes', OLD.valor, 'depois', NEW.valor) AS valor WHERE OLD.valor IS NOT NEW.valor
            UNION ALL
            SELECT 'unidade' AS campo, json_object('antes', OLD.unidade, 'depois', NEW.unidade) AS valor WHERE OLD.unidade IS NOT NEW.unidade
            UNION ALL
            SELECT 'padrao' AS campo, json_object('antes', OLD.padrao, 'depois', NEW.padrao) AS valor WHERE OLD.padrao IS NOT NEW.padrao
            UNION ALL
            SELECT 'ordem' AS campo, json_object('antes', OLD.ordem, 'depois', NEW.ordem) AS valor WHERE OLD.ordem IS NOT NEW.ordem
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_barragem_campo_auditoria_exclusao_fisica AFTER DELETE ON barragem_campo
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'barragem_campo', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'grupo_id', json_object('antes', OLD.grupo_id, 'depois', NULL),
            'chave', json_object('antes', OLD.chave, 'depois', NULL), 'rotulo', json_object('antes', OLD.rotulo, 'depois', NULL), 'tipo', json_object('antes', OLD.tipo, 'depois', NULL),
            'valor', json_object('antes', OLD.valor, 'depois', NULL), 'unidade', json_object('antes', OLD.unidade, 'depois', NULL), 'padrao', json_object('antes', OLD.padrao, 'depois', NULL),
            'ordem', json_object('antes', OLD.ordem, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL),
            'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL),
            'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- barragem_contato
CREATE TRIGGER tg_barragem_contato_auditoria_alteracao AFTER UPDATE ON barragem_contato
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.chave IS NOT NEW.chave
    OR OLD.papel IS NOT NEW.papel
    OR OLD.entidade IS NOT NEW.entidade
    OR OLD.responsavel IS NOT NEW.responsavel
    OR OLD.cargo IS NOT NEW.cargo
    OR OLD.meios IS NOT NEW.meios
    OR OLD.nivel_acionamento IS NOT NEW.nivel_acionamento
    OR OLD.substitui IS NOT NEW.substitui
    OR OLD.recebe_copia_pae IS NOT NEW.recebe_copia_pae
    OR OLD.ordem IS NOT NEW.ordem
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'barragem_contato', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'chave' AS campo, json_object('antes', OLD.chave, 'depois', NEW.chave) AS valor WHERE OLD.chave IS NOT NEW.chave
            UNION ALL
            SELECT 'papel' AS campo, json_object('antes', OLD.papel, 'depois', NEW.papel) AS valor WHERE OLD.papel IS NOT NEW.papel
            UNION ALL
            SELECT 'entidade' AS campo, json_object('antes', OLD.entidade, 'depois', NEW.entidade) AS valor WHERE OLD.entidade IS NOT NEW.entidade
            UNION ALL
            SELECT 'responsavel' AS campo, json_object('antes', OLD.responsavel, 'depois', NEW.responsavel) AS valor WHERE OLD.responsavel IS NOT NEW.responsavel
            UNION ALL
            SELECT 'cargo' AS campo, json_object('antes', OLD.cargo, 'depois', NEW.cargo) AS valor WHERE OLD.cargo IS NOT NEW.cargo
            UNION ALL
            SELECT 'meios' AS campo, json_object('antes', OLD.meios, 'depois', NEW.meios) AS valor WHERE OLD.meios IS NOT NEW.meios
            UNION ALL
            SELECT 'nivel_acionamento' AS campo, json_object('antes', OLD.nivel_acionamento, 'depois', NEW.nivel_acionamento) AS valor WHERE OLD.nivel_acionamento IS NOT NEW.nivel_acionamento
            UNION ALL
            SELECT 'substitui' AS campo, json_object('antes', OLD.substitui, 'depois', NEW.substitui) AS valor WHERE OLD.substitui IS NOT NEW.substitui
            UNION ALL
            SELECT 'recebe_copia_pae' AS campo, json_object('antes', OLD.recebe_copia_pae, 'depois', NEW.recebe_copia_pae) AS valor WHERE OLD.recebe_copia_pae IS NOT NEW.recebe_copia_pae
            UNION ALL
            SELECT 'ordem' AS campo, json_object('antes', OLD.ordem, 'depois', NEW.ordem) AS valor WHERE OLD.ordem IS NOT NEW.ordem
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_barragem_contato_auditoria_exclusao_fisica AFTER DELETE ON barragem_contato
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'barragem_contato', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'chave', json_object('antes', OLD.chave, 'depois', NULL),
            'papel', json_object('antes', OLD.papel, 'depois', NULL), 'entidade', json_object('antes', OLD.entidade, 'depois', NULL), 'responsavel', json_object('antes', OLD.responsavel, 'depois', NULL),
            'cargo', json_object('antes', OLD.cargo, 'depois', NULL), 'meios', json_object('antes', OLD.meios, 'depois', NULL), 'nivel_acionamento', json_object('antes', OLD.nivel_acionamento, 'depois', NULL),
            'substitui', json_object('antes', OLD.substitui, 'depois', NULL), 'recebe_copia_pae', json_object('antes', OLD.recebe_copia_pae, 'depois', NULL), 'ordem', json_object('antes', OLD.ordem, 'depois', NULL),
            'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL),
            'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- barragem_grupo
CREATE TRIGGER tg_barragem_grupo_auditoria_alteracao AFTER UPDATE ON barragem_grupo
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.chave IS NOT NEW.chave
    OR OLD.nome IS NOT NEW.nome
    OR OLD.ordem IS NOT NEW.ordem
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'barragem_grupo', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'chave' AS campo, json_object('antes', OLD.chave, 'depois', NEW.chave) AS valor WHERE OLD.chave IS NOT NEW.chave
            UNION ALL
            SELECT 'nome' AS campo, json_object('antes', OLD.nome, 'depois', NEW.nome) AS valor WHERE OLD.nome IS NOT NEW.nome
            UNION ALL
            SELECT 'ordem' AS campo, json_object('antes', OLD.ordem, 'depois', NEW.ordem) AS valor WHERE OLD.ordem IS NOT NEW.ordem
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_barragem_grupo_auditoria_exclusao_fisica AFTER DELETE ON barragem_grupo
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'barragem_grupo', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'chave', json_object('antes', OLD.chave, 'depois', NULL),
            'nome', json_object('antes', OLD.nome, 'depois', NULL), 'ordem', json_object('antes', OLD.ordem, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL),
            'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL),
            'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- calculo
CREATE TRIGGER tg_calculo_auditoria_alteracao AFTER UPDATE ON calculo
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.calculo IS NOT NEW.calculo
    OR OLD.titulo IS NOT NEW.titulo
    OR OLD.status IS NOT NEW.status
    OR OLD.entradas IS NOT NEW.entradas
    OR OLD.resultado IS NOT NEW.resultado
    OR OLD.versao_configuracao IS NOT NEW.versao_configuracao
    OR OLD.versao_motor IS NOT NEW.versao_motor
    OR OLD.executado_em IS NOT NEW.executado_em
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'calculo', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'calculo' AS campo, json_object('antes', OLD.calculo, 'depois', NEW.calculo) AS valor WHERE OLD.calculo IS NOT NEW.calculo
            UNION ALL
            SELECT 'titulo' AS campo, json_object('antes', OLD.titulo, 'depois', NEW.titulo) AS valor WHERE OLD.titulo IS NOT NEW.titulo
            UNION ALL
            SELECT 'status' AS campo, json_object('antes', OLD.status, 'depois', NEW.status) AS valor WHERE OLD.status IS NOT NEW.status
            UNION ALL
            SELECT 'entradas' AS campo, json_object('antes', OLD.entradas, 'depois', NEW.entradas) AS valor WHERE OLD.entradas IS NOT NEW.entradas
            UNION ALL
            SELECT 'resultado' AS campo, json_object('antes', OLD.resultado, 'depois', NEW.resultado) AS valor WHERE OLD.resultado IS NOT NEW.resultado
            UNION ALL
            SELECT 'versao_configuracao' AS campo, json_object('antes', OLD.versao_configuracao, 'depois', NEW.versao_configuracao) AS valor WHERE OLD.versao_configuracao IS NOT NEW.versao_configuracao
            UNION ALL
            SELECT 'versao_motor' AS campo, json_object('antes', OLD.versao_motor, 'depois', NEW.versao_motor) AS valor WHERE OLD.versao_motor IS NOT NEW.versao_motor
            UNION ALL
            SELECT 'executado_em' AS campo, json_object('antes', OLD.executado_em, 'depois', NEW.executado_em) AS valor WHERE OLD.executado_em IS NOT NEW.executado_em
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_calculo_auditoria_exclusao_fisica AFTER DELETE ON calculo
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'calculo', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'calculo', json_object('antes', OLD.calculo, 'depois', NULL),
            'titulo', json_object('antes', OLD.titulo, 'depois', NULL), 'status', json_object('antes', OLD.status, 'depois', NULL), 'entradas', json_object('antes', OLD.entradas, 'depois', NULL),
            'resultado', json_object('antes', OLD.resultado, 'depois', NULL), 'versao_configuracao', json_object('antes', OLD.versao_configuracao, 'depois', NULL), 'versao_motor', json_object('antes', OLD.versao_motor, 'depois', NULL),
            'executado_em', json_object('antes', OLD.executado_em, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL),
            'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL),
            'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- configuracao
CREATE TRIGGER tg_configuracao_auditoria_alteracao AFTER UPDATE ON configuracao
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.versao IS NOT NEW.versao
    OR OLD.conteudo_json IS NOT NEW.conteudo_json
    OR OLD.origem IS NOT NEW.origem
    OR OLD.vigente IS NOT NEW.vigente
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'configuracao', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'versao' AS campo, json_object('antes', OLD.versao, 'depois', NEW.versao) AS valor WHERE OLD.versao IS NOT NEW.versao
            UNION ALL
            SELECT 'conteudo_json' AS campo, json_object('antes', OLD.conteudo_json, 'depois', NEW.conteudo_json) AS valor WHERE OLD.conteudo_json IS NOT NEW.conteudo_json
            UNION ALL
            SELECT 'origem' AS campo, json_object('antes', OLD.origem, 'depois', NEW.origem) AS valor WHERE OLD.origem IS NOT NEW.origem
            UNION ALL
            SELECT 'vigente' AS campo, json_object('antes', OLD.vigente, 'depois', NEW.vigente) AS valor WHERE OLD.vigente IS NOT NEW.vigente
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_configuracao_auditoria_exclusao_fisica AFTER DELETE ON configuracao
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'configuracao', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'versao', json_object('antes', OLD.versao, 'depois', NULL),
            'conteudo_json', json_object('antes', OLD.conteudo_json, 'depois', NULL), 'origem', json_object('antes', OLD.origem, 'depois', NULL), 'vigente', json_object('antes', OLD.vigente, 'depois', NULL),
            'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL),
            'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- emergencia
CREATE TRIGGER tg_emergencia_auditoria_alteracao AFTER UPDATE ON emergencia
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.nivel IS NOT NEW.nivel
    OR OLD.descricao IS NOT NEW.descricao
    OR OLD.medidas IS NOT NEW.medidas
    OR OLD.notificacao_id IS NOT NEW.notificacao_id
    OR OLD.iniciada_em IS NOT NEW.iniciada_em
    OR OLD.proxima_comunicacao_em IS NOT NEW.proxima_comunicacao_em
    OR OLD.encerrada_em IS NOT NEW.encerrada_em
    OR OLD.encerrada_por IS NOT NEW.encerrada_por
    OR OLD.observacao_encerramento IS NOT NEW.observacao_encerramento
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'emergencia', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'nivel' AS campo, json_object('antes', OLD.nivel, 'depois', NEW.nivel) AS valor WHERE OLD.nivel IS NOT NEW.nivel
            UNION ALL
            SELECT 'descricao' AS campo, json_object('antes', OLD.descricao, 'depois', NEW.descricao) AS valor WHERE OLD.descricao IS NOT NEW.descricao
            UNION ALL
            SELECT 'medidas' AS campo, json_object('antes', OLD.medidas, 'depois', NEW.medidas) AS valor WHERE OLD.medidas IS NOT NEW.medidas
            UNION ALL
            SELECT 'notificacao_id' AS campo, json_object('antes', OLD.notificacao_id, 'depois', NEW.notificacao_id) AS valor WHERE OLD.notificacao_id IS NOT NEW.notificacao_id
            UNION ALL
            SELECT 'iniciada_em' AS campo, json_object('antes', OLD.iniciada_em, 'depois', NEW.iniciada_em) AS valor WHERE OLD.iniciada_em IS NOT NEW.iniciada_em
            UNION ALL
            SELECT 'proxima_comunicacao_em' AS campo, json_object('antes', OLD.proxima_comunicacao_em, 'depois', NEW.proxima_comunicacao_em) AS valor WHERE OLD.proxima_comunicacao_em IS NOT NEW.proxima_comunicacao_em
            UNION ALL
            SELECT 'encerrada_em' AS campo, json_object('antes', OLD.encerrada_em, 'depois', NEW.encerrada_em) AS valor WHERE OLD.encerrada_em IS NOT NEW.encerrada_em
            UNION ALL
            SELECT 'encerrada_por' AS campo, json_object('antes', OLD.encerrada_por, 'depois', NEW.encerrada_por) AS valor WHERE OLD.encerrada_por IS NOT NEW.encerrada_por
            UNION ALL
            SELECT 'observacao_encerramento' AS campo, json_object('antes', OLD.observacao_encerramento, 'depois', NEW.observacao_encerramento) AS valor WHERE OLD.observacao_encerramento IS NOT NEW.observacao_encerramento
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_emergencia_auditoria_exclusao_fisica AFTER DELETE ON emergencia
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'emergencia', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'nivel', json_object('antes', OLD.nivel, 'depois', NULL),
            'descricao', json_object('antes', OLD.descricao, 'depois', NULL), 'medidas', json_object('antes', OLD.medidas, 'depois', NULL), 'notificacao_id', json_object('antes', OLD.notificacao_id, 'depois', NULL),
            'iniciada_em', json_object('antes', OLD.iniciada_em, 'depois', NULL), 'proxima_comunicacao_em', json_object('antes', OLD.proxima_comunicacao_em, 'depois', NULL), 'encerrada_em', json_object('antes', OLD.encerrada_em, 'depois', NULL),
            'encerrada_por', json_object('antes', OLD.encerrada_por, 'depois', NULL), 'observacao_encerramento', json_object('antes', OLD.observacao_encerramento, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL),
            'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL),
            'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- emergencia_acionamento
CREATE TRIGGER tg_emergencia_acionamento_auditoria_alteracao AFTER UPDATE ON emergencia_acionamento
WHEN OLD.id IS NOT NEW.id
    OR OLD.emergencia_id IS NOT NEW.emergencia_id
    OR OLD.contato IS NOT NEW.contato
    OR OLD.entidade IS NOT NEW.entidade
    OR OLD.responsavel IS NOT NEW.responsavel
    OR OLD.papel IS NOT NEW.papel
    OR OLD.nivel IS NOT NEW.nivel
    OR OLD.meio IS NOT NEW.meio
    OR OLD.acionado_em IS NOT NEW.acionado_em
    OR OLD.observacao IS NOT NEW.observacao
    OR OLD.confirmado_em IS NOT NEW.confirmado_em
    OR OLD.confirmado_por IS NOT NEW.confirmado_por
    OR OLD.quem_confirmou IS NOT NEW.quem_confirmou
    OR OLD.observacao_confirmacao IS NOT NEW.observacao_confirmacao
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'emergencia_acionamento', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT (SELECT barragem_id FROM emergencia WHERE id = NEW.emergencia_id) AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'emergencia_id' AS campo, json_object('antes', OLD.emergencia_id, 'depois', NEW.emergencia_id) AS valor WHERE OLD.emergencia_id IS NOT NEW.emergencia_id
            UNION ALL
            SELECT 'contato' AS campo, json_object('antes', OLD.contato, 'depois', NEW.contato) AS valor WHERE OLD.contato IS NOT NEW.contato
            UNION ALL
            SELECT 'entidade' AS campo, json_object('antes', OLD.entidade, 'depois', NEW.entidade) AS valor WHERE OLD.entidade IS NOT NEW.entidade
            UNION ALL
            SELECT 'responsavel' AS campo, json_object('antes', OLD.responsavel, 'depois', NEW.responsavel) AS valor WHERE OLD.responsavel IS NOT NEW.responsavel
            UNION ALL
            SELECT 'papel' AS campo, json_object('antes', OLD.papel, 'depois', NEW.papel) AS valor WHERE OLD.papel IS NOT NEW.papel
            UNION ALL
            SELECT 'nivel' AS campo, json_object('antes', OLD.nivel, 'depois', NEW.nivel) AS valor WHERE OLD.nivel IS NOT NEW.nivel
            UNION ALL
            SELECT 'meio' AS campo, json_object('antes', OLD.meio, 'depois', NEW.meio) AS valor WHERE OLD.meio IS NOT NEW.meio
            UNION ALL
            SELECT 'acionado_em' AS campo, json_object('antes', OLD.acionado_em, 'depois', NEW.acionado_em) AS valor WHERE OLD.acionado_em IS NOT NEW.acionado_em
            UNION ALL
            SELECT 'observacao' AS campo, json_object('antes', OLD.observacao, 'depois', NEW.observacao) AS valor WHERE OLD.observacao IS NOT NEW.observacao
            UNION ALL
            SELECT 'confirmado_em' AS campo, json_object('antes', OLD.confirmado_em, 'depois', NEW.confirmado_em) AS valor WHERE OLD.confirmado_em IS NOT NEW.confirmado_em
            UNION ALL
            SELECT 'confirmado_por' AS campo, json_object('antes', OLD.confirmado_por, 'depois', NEW.confirmado_por) AS valor WHERE OLD.confirmado_por IS NOT NEW.confirmado_por
            UNION ALL
            SELECT 'quem_confirmou' AS campo, json_object('antes', OLD.quem_confirmou, 'depois', NEW.quem_confirmou) AS valor WHERE OLD.quem_confirmou IS NOT NEW.quem_confirmou
            UNION ALL
            SELECT 'observacao_confirmacao' AS campo, json_object('antes', OLD.observacao_confirmacao, 'depois', NEW.observacao_confirmacao) AS valor WHERE OLD.observacao_confirmacao IS NOT NEW.observacao_confirmacao
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_emergencia_acionamento_auditoria_exclusao_fisica AFTER DELETE ON emergencia_acionamento
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES ((SELECT barragem_id FROM emergencia WHERE id = OLD.emergencia_id), 'emergencia_acionamento', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'emergencia_id', json_object('antes', OLD.emergencia_id, 'depois', NULL), 'contato', json_object('antes', OLD.contato, 'depois', NULL),
            'entidade', json_object('antes', OLD.entidade, 'depois', NULL), 'responsavel', json_object('antes', OLD.responsavel, 'depois', NULL), 'papel', json_object('antes', OLD.papel, 'depois', NULL),
            'nivel', json_object('antes', OLD.nivel, 'depois', NULL), 'meio', json_object('antes', OLD.meio, 'depois', NULL), 'acionado_em', json_object('antes', OLD.acionado_em, 'depois', NULL),
            'observacao', json_object('antes', OLD.observacao, 'depois', NULL), 'confirmado_em', json_object('antes', OLD.confirmado_em, 'depois', NULL), 'confirmado_por', json_object('antes', OLD.confirmado_por, 'depois', NULL),
            'quem_confirmou', json_object('antes', OLD.quem_confirmou, 'depois', NULL), 'observacao_confirmacao', json_object('antes', OLD.observacao_confirmacao, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL),
            'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL),
            'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- emergencia_documento
CREATE TRIGGER tg_emergencia_documento_auditoria_alteracao AFTER UPDATE ON emergencia_documento
WHEN OLD.id IS NOT NEW.id
    OR OLD.emergencia_id IS NOT NEW.emergencia_id
    OR OLD.tipo IS NOT NEW.tipo
    OR OLD.nivel IS NOT NEW.nivel
    OR OLD.emitido_em IS NOT NEW.emitido_em
    OR OLD.texto IS NOT NEW.texto
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'emergencia_documento', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT (SELECT barragem_id FROM emergencia WHERE id = NEW.emergencia_id) AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'emergencia_id' AS campo, json_object('antes', OLD.emergencia_id, 'depois', NEW.emergencia_id) AS valor WHERE OLD.emergencia_id IS NOT NEW.emergencia_id
            UNION ALL
            SELECT 'tipo' AS campo, json_object('antes', OLD.tipo, 'depois', NEW.tipo) AS valor WHERE OLD.tipo IS NOT NEW.tipo
            UNION ALL
            SELECT 'nivel' AS campo, json_object('antes', OLD.nivel, 'depois', NEW.nivel) AS valor WHERE OLD.nivel IS NOT NEW.nivel
            UNION ALL
            SELECT 'emitido_em' AS campo, json_object('antes', OLD.emitido_em, 'depois', NEW.emitido_em) AS valor WHERE OLD.emitido_em IS NOT NEW.emitido_em
            UNION ALL
            SELECT 'texto' AS campo, json_object('antes', OLD.texto, 'depois', NEW.texto) AS valor WHERE OLD.texto IS NOT NEW.texto
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_emergencia_documento_auditoria_exclusao_fisica AFTER DELETE ON emergencia_documento
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES ((SELECT barragem_id FROM emergencia WHERE id = OLD.emergencia_id), 'emergencia_documento', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'emergencia_id', json_object('antes', OLD.emergencia_id, 'depois', NULL), 'tipo', json_object('antes', OLD.tipo, 'depois', NULL),
            'nivel', json_object('antes', OLD.nivel, 'depois', NULL), 'emitido_em', json_object('antes', OLD.emitido_em, 'depois', NULL), 'texto', json_object('antes', OLD.texto, 'depois', NULL),
            'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL),
            'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- lacuna
CREATE TRIGGER tg_lacuna_auditoria_alteracao AFTER UPDATE ON lacuna
WHEN OLD.id IS NOT NEW.id
    OR OLD.processamento_id IS NOT NEW.processamento_id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.instrumento IS NOT NEW.instrumento
    OR OLD.inicio IS NOT NEW.inicio
    OR OLD.fim IS NOT NEW.fim
    OR OLD.fuso IS NOT NEW.fuso
    OR OLD.duracao_s IS NOT NEW.duracao_s
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'lacuna', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'processamento_id' AS campo, json_object('antes', OLD.processamento_id, 'depois', NEW.processamento_id) AS valor WHERE OLD.processamento_id IS NOT NEW.processamento_id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'instrumento' AS campo, json_object('antes', OLD.instrumento, 'depois', NEW.instrumento) AS valor WHERE OLD.instrumento IS NOT NEW.instrumento
            UNION ALL
            SELECT 'inicio' AS campo, json_object('antes', OLD.inicio, 'depois', NEW.inicio) AS valor WHERE OLD.inicio IS NOT NEW.inicio
            UNION ALL
            SELECT 'fim' AS campo, json_object('antes', OLD.fim, 'depois', NEW.fim) AS valor WHERE OLD.fim IS NOT NEW.fim
            UNION ALL
            SELECT 'fuso' AS campo, json_object('antes', OLD.fuso, 'depois', NEW.fuso) AS valor WHERE OLD.fuso IS NOT NEW.fuso
            UNION ALL
            SELECT 'duracao_s' AS campo, json_object('antes', OLD.duracao_s, 'depois', NEW.duracao_s) AS valor WHERE OLD.duracao_s IS NOT NEW.duracao_s
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_lacuna_auditoria_exclusao_fisica AFTER DELETE ON lacuna
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'lacuna', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'processamento_id', json_object('antes', OLD.processamento_id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL),
            'instrumento', json_object('antes', OLD.instrumento, 'depois', NULL), 'inicio', json_object('antes', OLD.inicio, 'depois', NULL), 'fim', json_object('antes', OLD.fim, 'depois', NULL),
            'fuso', json_object('antes', OLD.fuso, 'depois', NULL), 'duracao_s', json_object('antes', OLD.duracao_s, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL),
            'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL),
            'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- medicao
CREATE TRIGGER tg_medicao_auditoria_alteracao AFTER UPDATE ON medicao
WHEN OLD.id IS NOT NEW.id
    OR OLD.processamento_id IS NOT NEW.processamento_id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.instrumento IS NOT NEW.instrumento
    OR OLD.tipo IS NOT NEW.tipo
    OR OLD.momento IS NOT NEW.momento
    OR OLD.fuso IS NOT NEW.fuso
    OR OLD.valor IS NOT NEW.valor
    OR OLD.valor_original IS NOT NEW.valor_original
    OR OLD.unidade_original IS NOT NEW.unidade_original
    OR OLD.flags IS NOT NEW.flags
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'medicao', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'processamento_id' AS campo, json_object('antes', OLD.processamento_id, 'depois', NEW.processamento_id) AS valor WHERE OLD.processamento_id IS NOT NEW.processamento_id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'instrumento' AS campo, json_object('antes', OLD.instrumento, 'depois', NEW.instrumento) AS valor WHERE OLD.instrumento IS NOT NEW.instrumento
            UNION ALL
            SELECT 'tipo' AS campo, json_object('antes', OLD.tipo, 'depois', NEW.tipo) AS valor WHERE OLD.tipo IS NOT NEW.tipo
            UNION ALL
            SELECT 'momento' AS campo, json_object('antes', OLD.momento, 'depois', NEW.momento) AS valor WHERE OLD.momento IS NOT NEW.momento
            UNION ALL
            SELECT 'fuso' AS campo, json_object('antes', OLD.fuso, 'depois', NEW.fuso) AS valor WHERE OLD.fuso IS NOT NEW.fuso
            UNION ALL
            SELECT 'valor' AS campo, json_object('antes', OLD.valor, 'depois', NEW.valor) AS valor WHERE OLD.valor IS NOT NEW.valor
            UNION ALL
            SELECT 'valor_original' AS campo, json_object('antes', OLD.valor_original, 'depois', NEW.valor_original) AS valor WHERE OLD.valor_original IS NOT NEW.valor_original
            UNION ALL
            SELECT 'unidade_original' AS campo, json_object('antes', OLD.unidade_original, 'depois', NEW.unidade_original) AS valor WHERE OLD.unidade_original IS NOT NEW.unidade_original
            UNION ALL
            SELECT 'flags' AS campo, json_object('antes', OLD.flags, 'depois', NEW.flags) AS valor WHERE OLD.flags IS NOT NEW.flags
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_medicao_auditoria_exclusao_fisica AFTER DELETE ON medicao
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'medicao', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'processamento_id', json_object('antes', OLD.processamento_id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL),
            'instrumento', json_object('antes', OLD.instrumento, 'depois', NULL), 'tipo', json_object('antes', OLD.tipo, 'depois', NULL), 'momento', json_object('antes', OLD.momento, 'depois', NULL),
            'fuso', json_object('antes', OLD.fuso, 'depois', NULL), 'valor', json_object('antes', OLD.valor, 'depois', NULL), 'valor_original', json_object('antes', OLD.valor_original, 'depois', NULL),
            'unidade_original', json_object('antes', OLD.unidade_original, 'depois', NULL), 'flags', json_object('antes', OLD.flags, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL),
            'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL),
            'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- notificacao
CREATE TRIGGER tg_notificacao_auditoria_alteracao AFTER UPDATE ON notificacao
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.instrumento IS NOT NEW.instrumento
    OR OLD.tipo_alerta IS NOT NEW.tipo_alerta
    OR OLD.categoria IS NOT NEW.categoria
    OR OLD.severidade IS NOT NEW.severidade
    OR OLD.mensagem IS NOT NEW.mensagem
    OR OLD.leitura_suspeita IS NOT NEW.leitura_suspeita
    OR OLD.nivel_resposta IS NOT NEW.nivel_resposta
    OR OLD.ocorrencias IS NOT NEW.ocorrencias
    OR OLD.reconhecida_em IS NOT NEW.reconhecida_em
    OR OLD.reconhecida_por IS NOT NEW.reconhecida_por
    OR OLD.observacao IS NOT NEW.observacao
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'notificacao', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'instrumento' AS campo, json_object('antes', OLD.instrumento, 'depois', NEW.instrumento) AS valor WHERE OLD.instrumento IS NOT NEW.instrumento
            UNION ALL
            SELECT 'tipo_alerta' AS campo, json_object('antes', OLD.tipo_alerta, 'depois', NEW.tipo_alerta) AS valor WHERE OLD.tipo_alerta IS NOT NEW.tipo_alerta
            UNION ALL
            SELECT 'categoria' AS campo, json_object('antes', OLD.categoria, 'depois', NEW.categoria) AS valor WHERE OLD.categoria IS NOT NEW.categoria
            UNION ALL
            SELECT 'severidade' AS campo, json_object('antes', OLD.severidade, 'depois', NEW.severidade) AS valor WHERE OLD.severidade IS NOT NEW.severidade
            UNION ALL
            SELECT 'mensagem' AS campo, json_object('antes', OLD.mensagem, 'depois', NEW.mensagem) AS valor WHERE OLD.mensagem IS NOT NEW.mensagem
            UNION ALL
            SELECT 'leitura_suspeita' AS campo, json_object('antes', OLD.leitura_suspeita, 'depois', NEW.leitura_suspeita) AS valor WHERE OLD.leitura_suspeita IS NOT NEW.leitura_suspeita
            UNION ALL
            SELECT 'nivel_resposta' AS campo, json_object('antes', OLD.nivel_resposta, 'depois', NEW.nivel_resposta) AS valor WHERE OLD.nivel_resposta IS NOT NEW.nivel_resposta
            UNION ALL
            SELECT 'ocorrencias' AS campo, json_object('antes', OLD.ocorrencias, 'depois', NEW.ocorrencias) AS valor WHERE OLD.ocorrencias IS NOT NEW.ocorrencias
            UNION ALL
            SELECT 'reconhecida_em' AS campo, json_object('antes', OLD.reconhecida_em, 'depois', NEW.reconhecida_em) AS valor WHERE OLD.reconhecida_em IS NOT NEW.reconhecida_em
            UNION ALL
            SELECT 'reconhecida_por' AS campo, json_object('antes', OLD.reconhecida_por, 'depois', NEW.reconhecida_por) AS valor WHERE OLD.reconhecida_por IS NOT NEW.reconhecida_por
            UNION ALL
            SELECT 'observacao' AS campo, json_object('antes', OLD.observacao, 'depois', NEW.observacao) AS valor WHERE OLD.observacao IS NOT NEW.observacao
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_notificacao_auditoria_exclusao_fisica AFTER DELETE ON notificacao
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'notificacao', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'instrumento', json_object('antes', OLD.instrumento, 'depois', NULL),
            'tipo_alerta', json_object('antes', OLD.tipo_alerta, 'depois', NULL), 'categoria', json_object('antes', OLD.categoria, 'depois', NULL), 'severidade', json_object('antes', OLD.severidade, 'depois', NULL),
            'mensagem', json_object('antes', OLD.mensagem, 'depois', NULL), 'leitura_suspeita', json_object('antes', OLD.leitura_suspeita, 'depois', NULL), 'nivel_resposta', json_object('antes', OLD.nivel_resposta, 'depois', NULL),
            'ocorrencias', json_object('antes', OLD.ocorrencias, 'depois', NULL), 'reconhecida_em', json_object('antes', OLD.reconhecida_em, 'depois', NULL), 'reconhecida_por', json_object('antes', OLD.reconhecida_por, 'depois', NULL),
            'observacao', json_object('antes', OLD.observacao, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL),
            'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL),
            'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- processamento
CREATE TRIGGER tg_processamento_auditoria_alteracao AFTER UPDATE ON processamento
WHEN OLD.id IS NOT NEW.id
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.configuracao_id IS NOT NEW.configuracao_id
    OR OLD.origem IS NOT NEW.origem
    OR OLD.arquivo IS NOT NEW.arquivo
    OR OLD.status_barragem IS NOT NEW.status_barragem
    OR OLD.status_dados IS NOT NEW.status_dados
    OR OLD.nivel_resposta IS NOT NEW.nivel_resposta
    OR OLD.recebidas IS NOT NEW.recebidas
    OR OLD.gravadas IS NOT NEW.gravadas
    OR OLD.ja_registradas IS NOT NEW.ja_registradas
    OR OLD.rejeitadas IS NOT NEW.rejeitadas
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'processamento', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'configuracao_id' AS campo, json_object('antes', OLD.configuracao_id, 'depois', NEW.configuracao_id) AS valor WHERE OLD.configuracao_id IS NOT NEW.configuracao_id
            UNION ALL
            SELECT 'origem' AS campo, json_object('antes', OLD.origem, 'depois', NEW.origem) AS valor WHERE OLD.origem IS NOT NEW.origem
            UNION ALL
            SELECT 'arquivo' AS campo, json_object('antes', OLD.arquivo, 'depois', NEW.arquivo) AS valor WHERE OLD.arquivo IS NOT NEW.arquivo
            UNION ALL
            SELECT 'status_barragem' AS campo, json_object('antes', OLD.status_barragem, 'depois', NEW.status_barragem) AS valor WHERE OLD.status_barragem IS NOT NEW.status_barragem
            UNION ALL
            SELECT 'status_dados' AS campo, json_object('antes', OLD.status_dados, 'depois', NEW.status_dados) AS valor WHERE OLD.status_dados IS NOT NEW.status_dados
            UNION ALL
            SELECT 'nivel_resposta' AS campo, json_object('antes', OLD.nivel_resposta, 'depois', NEW.nivel_resposta) AS valor WHERE OLD.nivel_resposta IS NOT NEW.nivel_resposta
            UNION ALL
            SELECT 'recebidas' AS campo, json_object('antes', OLD.recebidas, 'depois', NEW.recebidas) AS valor WHERE OLD.recebidas IS NOT NEW.recebidas
            UNION ALL
            SELECT 'gravadas' AS campo, json_object('antes', OLD.gravadas, 'depois', NEW.gravadas) AS valor WHERE OLD.gravadas IS NOT NEW.gravadas
            UNION ALL
            SELECT 'ja_registradas' AS campo, json_object('antes', OLD.ja_registradas, 'depois', NEW.ja_registradas) AS valor WHERE OLD.ja_registradas IS NOT NEW.ja_registradas
            UNION ALL
            SELECT 'rejeitadas' AS campo, json_object('antes', OLD.rejeitadas, 'depois', NEW.rejeitadas) AS valor WHERE OLD.rejeitadas IS NOT NEW.rejeitadas
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_processamento_auditoria_exclusao_fisica AFTER DELETE ON processamento
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'processamento', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL), 'configuracao_id', json_object('antes', OLD.configuracao_id, 'depois', NULL),
            'origem', json_object('antes', OLD.origem, 'depois', NULL), 'arquivo', json_object('antes', OLD.arquivo, 'depois', NULL), 'status_barragem', json_object('antes', OLD.status_barragem, 'depois', NULL),
            'status_dados', json_object('antes', OLD.status_dados, 'depois', NULL), 'nivel_resposta', json_object('antes', OLD.nivel_resposta, 'depois', NULL), 'recebidas', json_object('antes', OLD.recebidas, 'depois', NULL),
            'gravadas', json_object('antes', OLD.gravadas, 'depois', NULL), 'ja_registradas', json_object('antes', OLD.ja_registradas, 'depois', NULL), 'rejeitadas', json_object('antes', OLD.rejeitadas, 'depois', NULL),
            'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL),
            'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- rejeicao
CREATE TRIGGER tg_rejeicao_auditoria_alteracao AFTER UPDATE ON rejeicao
WHEN OLD.id IS NOT NEW.id
    OR OLD.processamento_id IS NOT NEW.processamento_id
    OR OLD.indice IS NOT NEW.indice
    OR OLD.codigo IS NOT NEW.codigo
    OR OLD.mensagem IS NOT NEW.mensagem
    OR OLD.instrumento IS NOT NEW.instrumento
    OR OLD.tipo IS NOT NEW.tipo
    OR OLD.momento IS NOT NEW.momento
    OR OLD.valor IS NOT NEW.valor
    OR OLD.unidade IS NOT NEW.unidade
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'rejeicao', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT (SELECT barragem_id FROM processamento WHERE id = NEW.processamento_id) AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'processamento_id' AS campo, json_object('antes', OLD.processamento_id, 'depois', NEW.processamento_id) AS valor WHERE OLD.processamento_id IS NOT NEW.processamento_id
            UNION ALL
            SELECT 'indice' AS campo, json_object('antes', OLD.indice, 'depois', NEW.indice) AS valor WHERE OLD.indice IS NOT NEW.indice
            UNION ALL
            SELECT 'codigo' AS campo, json_object('antes', OLD.codigo, 'depois', NEW.codigo) AS valor WHERE OLD.codigo IS NOT NEW.codigo
            UNION ALL
            SELECT 'mensagem' AS campo, json_object('antes', OLD.mensagem, 'depois', NEW.mensagem) AS valor WHERE OLD.mensagem IS NOT NEW.mensagem
            UNION ALL
            SELECT 'instrumento' AS campo, json_object('antes', OLD.instrumento, 'depois', NEW.instrumento) AS valor WHERE OLD.instrumento IS NOT NEW.instrumento
            UNION ALL
            SELECT 'tipo' AS campo, json_object('antes', OLD.tipo, 'depois', NEW.tipo) AS valor WHERE OLD.tipo IS NOT NEW.tipo
            UNION ALL
            SELECT 'momento' AS campo, json_object('antes', OLD.momento, 'depois', NEW.momento) AS valor WHERE OLD.momento IS NOT NEW.momento
            UNION ALL
            SELECT 'valor' AS campo, json_object('antes', OLD.valor, 'depois', NEW.valor) AS valor WHERE OLD.valor IS NOT NEW.valor
            UNION ALL
            SELECT 'unidade' AS campo, json_object('antes', OLD.unidade, 'depois', NEW.unidade) AS valor WHERE OLD.unidade IS NOT NEW.unidade
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste)) AS alteracoes);
END;
CREATE TRIGGER tg_rejeicao_auditoria_exclusao_fisica AFTER DELETE ON rejeicao
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES ((SELECT barragem_id FROM processamento WHERE id = OLD.processamento_id), 'rejeicao', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'processamento_id', json_object('antes', OLD.processamento_id, 'depois', NULL), 'indice', json_object('antes', OLD.indice, 'depois', NULL),
            'codigo', json_object('antes', OLD.codigo, 'depois', NULL), 'mensagem', json_object('antes', OLD.mensagem, 'depois', NULL), 'instrumento', json_object('antes', OLD.instrumento, 'depois', NULL),
            'tipo', json_object('antes', OLD.tipo, 'depois', NULL), 'momento', json_object('antes', OLD.momento, 'depois', NULL), 'valor', json_object('antes', OLD.valor, 'depois', NULL),
            'unidade', json_object('antes', OLD.unidade, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL), 'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL),
            'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL), 'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL),
            'teste', json_object('antes', OLD.teste, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;

-- usuario
CREATE TRIGGER tg_usuario_auditoria_alteracao AFTER UPDATE ON usuario
WHEN OLD.id IS NOT NEW.id
    OR OLD.nome IS NOT NEW.nome
    OR OLD.criado_em IS NOT NEW.criado_em
    OR OLD.criado_por IS NOT NEW.criado_por
    OR OLD.excluido_em IS NOT NEW.excluido_em
    OR OLD.teste IS NOT NEW.teste
    OR OLD.barragem_id IS NOT NEW.barragem_id
    OR OLD.login IS NOT NEW.login
    OR OLD.versao_cadastro IS NOT NEW.versao_cadastro
    OR OLD.perfil IS NOT NEW.perfil
    OR OLD.email IS NOT NEW.email
    OR OLD.telefone IS NOT NEW.telefone
    OR OLD.cargo IS NOT NEW.cargo
    OR OLD.registro_profissional IS NOT NEW.registro_profissional
    OR OLD.permissoes_liberadas IS NOT NEW.permissoes_liberadas
    OR OLD.permissoes_retiradas IS NOT NEW.permissoes_retiradas
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    SELECT barragem_id, 'usuario', registro, operacao, alteracoes, momento, NEW.atualizado_por, momento, NEW.atualizado_por, NEW.teste
    FROM (SELECT NEW.barragem_id AS barragem_id,
            CAST(NEW.id AS TEXT) AS registro,
            CASE WHEN OLD.excluido_em IS NULL AND NEW.excluido_em IS NOT NULL THEN 'EXCLUSAO'
                 WHEN OLD.excluido_em IS NOT NULL AND NEW.excluido_em IS NULL THEN 'RESTAURACAO'
                 ELSE 'ALTERACAO' END AS operacao,
            CASE WHEN NEW.atualizado_em IS NOT OLD.atualizado_em THEN NEW.atualizado_em ELSE strftime('%Y-%m-%dT%H:%M:%fZ', 'now') END AS momento,
            (SELECT json_group_object(campo, json(valor)) FROM (
            SELECT 'id' AS campo, json_object('antes', OLD.id, 'depois', NEW.id) AS valor WHERE OLD.id IS NOT NEW.id
            UNION ALL
            SELECT 'nome' AS campo, json_object('antes', OLD.nome, 'depois', NEW.nome) AS valor WHERE OLD.nome IS NOT NEW.nome
            UNION ALL
            SELECT 'criado_em' AS campo, json_object('antes', OLD.criado_em, 'depois', NEW.criado_em) AS valor WHERE OLD.criado_em IS NOT NEW.criado_em
            UNION ALL
            SELECT 'criado_por' AS campo, json_object('antes', OLD.criado_por, 'depois', NEW.criado_por) AS valor WHERE OLD.criado_por IS NOT NEW.criado_por
            UNION ALL
            SELECT 'excluido_em' AS campo, json_object('antes', OLD.excluido_em, 'depois', NEW.excluido_em) AS valor WHERE OLD.excluido_em IS NOT NEW.excluido_em
            UNION ALL
            SELECT 'teste' AS campo, json_object('antes', OLD.teste, 'depois', NEW.teste) AS valor WHERE OLD.teste IS NOT NEW.teste
            UNION ALL
            SELECT 'barragem_id' AS campo, json_object('antes', OLD.barragem_id, 'depois', NEW.barragem_id) AS valor WHERE OLD.barragem_id IS NOT NEW.barragem_id
            UNION ALL
            SELECT 'login' AS campo, json_object('antes', OLD.login, 'depois', NEW.login) AS valor WHERE OLD.login IS NOT NEW.login
            UNION ALL
            SELECT 'versao_cadastro' AS campo, json_object('antes', OLD.versao_cadastro, 'depois', NEW.versao_cadastro) AS valor WHERE OLD.versao_cadastro IS NOT NEW.versao_cadastro
            UNION ALL
            SELECT 'senha_hash' AS campo, json_object('antes', '(oculta)', 'depois', '(alterada)') AS valor WHERE OLD.senha_hash IS NOT NEW.senha_hash
            UNION ALL
            SELECT 'perfil' AS campo, json_object('antes', OLD.perfil, 'depois', NEW.perfil) AS valor WHERE OLD.perfil IS NOT NEW.perfil
            UNION ALL
            SELECT 'email' AS campo, json_object('antes', OLD.email, 'depois', NEW.email) AS valor WHERE OLD.email IS NOT NEW.email
            UNION ALL
            SELECT 'telefone' AS campo, json_object('antes', OLD.telefone, 'depois', NEW.telefone) AS valor WHERE OLD.telefone IS NOT NEW.telefone
            UNION ALL
            SELECT 'cargo' AS campo, json_object('antes', OLD.cargo, 'depois', NEW.cargo) AS valor WHERE OLD.cargo IS NOT NEW.cargo
            UNION ALL
            SELECT 'registro_profissional' AS campo, json_object('antes', OLD.registro_profissional, 'depois', NEW.registro_profissional) AS valor WHERE OLD.registro_profissional IS NOT NEW.registro_profissional
            UNION ALL
            SELECT 'bloqueado' AS campo, json_object('antes', OLD.bloqueado, 'depois', NEW.bloqueado) AS valor WHERE OLD.bloqueado IS NOT NEW.bloqueado
            UNION ALL
            SELECT 'trocar_senha' AS campo, json_object('antes', OLD.trocar_senha, 'depois', NEW.trocar_senha) AS valor WHERE OLD.trocar_senha IS NOT NEW.trocar_senha
            UNION ALL
            SELECT 'permissoes_liberadas' AS campo, json_object('antes', OLD.permissoes_liberadas, 'depois', NEW.permissoes_liberadas) AS valor WHERE OLD.permissoes_liberadas IS NOT NEW.permissoes_liberadas
            UNION ALL
            SELECT 'permissoes_retiradas' AS campo, json_object('antes', OLD.permissoes_retiradas, 'depois', NEW.permissoes_retiradas) AS valor WHERE OLD.permissoes_retiradas IS NOT NEW.permissoes_retiradas)) AS alteracoes);
END;
CREATE TRIGGER tg_usuario_auditoria_exclusao_fisica AFTER DELETE ON usuario
BEGIN
    INSERT INTO auditoria (barragem_id, tabela, registro, operacao, alteracoes,
        criado_em, criado_por, atualizado_em, atualizado_por, teste)
    VALUES (OLD.barragem_id, 'usuario', CAST(OLD.id AS TEXT), 'EXCLUSAO_FISICA',
        json_object(
            'id', json_object('antes', OLD.id, 'depois', NULL), 'nome', json_object('antes', OLD.nome, 'depois', NULL), 'criado_em', json_object('antes', OLD.criado_em, 'depois', NULL),
            'criado_por', json_object('antes', OLD.criado_por, 'depois', NULL), 'atualizado_em', json_object('antes', OLD.atualizado_em, 'depois', NULL), 'atualizado_por', json_object('antes', OLD.atualizado_por, 'depois', NULL),
            'excluido_em', json_object('antes', OLD.excluido_em, 'depois', NULL), 'teste', json_object('antes', OLD.teste, 'depois', NULL), 'barragem_id', json_object('antes', OLD.barragem_id, 'depois', NULL),
            'login', json_object('antes', OLD.login, 'depois', NULL), 'versao_cadastro', json_object('antes', OLD.versao_cadastro, 'depois', NULL), 'senha_hash', json_object('antes', '(oculta)', 'depois', NULL),
            'perfil', json_object('antes', OLD.perfil, 'depois', NULL), 'email', json_object('antes', OLD.email, 'depois', NULL), 'telefone', json_object('antes', OLD.telefone, 'depois', NULL),
            'cargo', json_object('antes', OLD.cargo, 'depois', NULL), 'registro_profissional', json_object('antes', OLD.registro_profissional, 'depois', NULL), 'bloqueado', json_object('antes', OLD.bloqueado, 'depois', NULL),
            'tentativas_falhas', json_object('antes', OLD.tentativas_falhas, 'depois', NULL), 'trocar_senha', json_object('antes', OLD.trocar_senha, 'depois', NULL), 'ultimo_acesso', json_object('antes', OLD.ultimo_acesso, 'depois', NULL),
            'permissoes_liberadas', json_object('antes', OLD.permissoes_liberadas, 'depois', NULL), 'permissoes_retiradas', json_object('antes', OLD.permissoes_retiradas, 'depois', NULL)),
        strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, strftime('%Y-%m-%dT%H:%M:%fZ', 'now'), 1, OLD.teste);
END;
