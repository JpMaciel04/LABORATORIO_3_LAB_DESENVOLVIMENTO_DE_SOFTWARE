-- Sistema de Moeda Estudantil - Lab05 (Release 3)
-- 2.3 Ciclo de vida dos resgates (padrão State): situação, validade e utilização do cupom.
-- 2.6 Histórico e reversão de operações (padrão Command): registro das operações, estorno compensatório
--     e perfil de administrador, responsável pelos estornos.

-- ===== Perfil ADMINISTRADOR (novo subtipo de usuario) =====
ALTER TABLE usuario DROP CONSTRAINT ck_usuario_tipo;
ALTER TABLE usuario ADD CONSTRAINT ck_usuario_tipo CHECK (tipo IN ('ALUNO', 'PROFESSOR', 'EMPRESA', 'ADMINISTRADOR'));

CREATE TABLE administrador (
    id BIGINT NOT NULL,
    CONSTRAINT pk_administrador PRIMARY KEY (id),
    CONSTRAINT fk_administrador_usuario FOREIGN KEY (id) REFERENCES usuario (id)
);

-- Administrador inicial. Senha: admin123 (hash BCrypt).
INSERT INTO usuario (tipo, nome, email, senha, ativo) VALUES
    ('ADMINISTRADOR', 'Administrador do Sistema', 'admin@moedaestudantil.pucminas.br',
     '$2a$10$YTiFq8r2kVMesohqiK2OouK8FUzRTBSjHSp4N0k9wkJBf/P2Y4BiK', TRUE);
INSERT INTO administrador (id) SELECT id FROM usuario WHERE email = 'admin@moedaestudantil.pucminas.br';

-- ===== Ciclo de vida do resgate e transação de estorno =====
ALTER TABLE transacao ADD COLUMN situacao VARCHAR(30);
ALTER TABLE transacao ADD COLUMN valido_ate DATETIME(6);
ALTER TABLE transacao ADD COLUMN data_utilizacao DATETIME(6);
ALTER TABLE transacao ADD COLUMN motivo_cancelamento VARCHAR(500);
ALTER TABLE transacao ADD COLUMN transacao_original_id BIGINT;
ALTER TABLE transacao ADD CONSTRAINT fk_transacao_original FOREIGN KEY (transacao_original_id) REFERENCES transacao (id);

-- Resgates anteriores à Release 3: o cupom foi emitido e ainda pode ser usado por 30 dias a partir do resgate.
UPDATE transacao
SET situacao = 'AGUARDANDO_UTILIZACAO', valido_ate = TIMESTAMPADD(DAY, 30, data_hora)
WHERE tipo = 'RESGATE_VANTAGEM';

ALTER TABLE transacao DROP CONSTRAINT ck_transacao_tipo;
ALTER TABLE transacao ADD CONSTRAINT ck_transacao_tipo CHECK (
    (tipo = 'CREDITO_SEMESTRAL' AND semestre IS NOT NULL
        AND conta_origem_id IS NULL AND conta_destino_id IS NOT NULL)
    OR (tipo = 'ENVIO_MOEDAS' AND motivo IS NOT NULL
        AND conta_origem_id IS NOT NULL AND conta_destino_id IS NOT NULL)
    OR (tipo = 'RESGATE_VANTAGEM' AND codigo_cupom IS NOT NULL AND vantagem_id IS NOT NULL AND situacao IS NOT NULL
        AND conta_origem_id IS NOT NULL AND conta_destino_id IS NULL)
    OR (tipo = 'ESTORNO' AND transacao_original_id IS NOT NULL AND motivo IS NOT NULL
        AND (conta_origem_id IS NOT NULL OR conta_destino_id IS NOT NULL))
);
ALTER TABLE transacao ADD CONSTRAINT ck_transacao_situacao CHECK (situacao IS NULL OR situacao IN
    ('SOLICITADO', 'AGUARDANDO_UTILIZACAO', 'CONFIRMADO', 'CANCELADO', 'EXPIRADO'));

-- Busca diária dos cupons vencidos.
CREATE INDEX ix_transacao_situacao_validade ON transacao (situacao, valido_ate);

-- ===== Histórico de operações (cada linha é um comando registrado) =====
CREATE TABLE registro_operacao (
    id                   BIGINT       NOT NULL AUTO_INCREMENT,
    tipo                 VARCHAR(30)  NOT NULL,
    status               VARCHAR(20)  NOT NULL,
    solicitante_id       BIGINT       NOT NULL,
    aluno_id             BIGINT,
    vantagem_id          BIGINT,
    valor                INT,
    motivo               VARCHAR(500),
    registrada_em        DATETIME(6)  NOT NULL,
    agendada_para        DATETIME(6),
    efetivada_em         DATETIME(6),
    cancelada_em         DATETIME(6),
    motivo_falha         VARCHAR(500),
    transacao_id         BIGINT,
    operacao_original_id BIGINT,
    estornada_por_id     BIGINT,
    versao               BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT pk_registro_operacao PRIMARY KEY (id),
    CONSTRAINT fk_registro_operacao_solicitante FOREIGN KEY (solicitante_id) REFERENCES usuario (id),
    CONSTRAINT fk_registro_operacao_aluno FOREIGN KEY (aluno_id) REFERENCES aluno (id),
    CONSTRAINT fk_registro_operacao_vantagem FOREIGN KEY (vantagem_id) REFERENCES vantagem (id),
    CONSTRAINT fk_registro_operacao_transacao FOREIGN KEY (transacao_id) REFERENCES transacao (id),
    CONSTRAINT fk_registro_operacao_original FOREIGN KEY (operacao_original_id) REFERENCES registro_operacao (id),
    CONSTRAINT fk_registro_operacao_estorno FOREIGN KEY (estornada_por_id) REFERENCES registro_operacao (id),
    CONSTRAINT ck_registro_operacao_tipo CHECK (tipo IN ('ENVIO_MOEDAS', 'RESGATE_VANTAGEM', 'ESTORNO')),
    CONSTRAINT ck_registro_operacao_status CHECK (status IN
        ('PENDENTE', 'EM_EXECUCAO', 'EFETIVADA', 'FALHOU', 'CANCELADA', 'ESTORNADA')),
    CONSTRAINT ck_registro_operacao_valor CHECK (valor IS NULL OR valor > 0)
);

CREATE INDEX ix_registro_operacao_agenda ON registro_operacao (status, agendada_para);
CREATE INDEX ix_registro_operacao_solicitante ON registro_operacao (solicitante_id, registrada_em);
