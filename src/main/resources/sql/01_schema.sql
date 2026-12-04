-- Schema simplificado do projeto Tatu Wallet (banco tatuwallet_aps)

CREATE TABLE usuario (
    id    BIGSERIAL    PRIMARY KEY,
    nome  VARCHAR(120) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE
);

CREATE TABLE carteira (
    id         BIGSERIAL   PRIMARY KEY,
    usuario_id BIGINT      NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    endereco   VARCHAR(42) NOT NULL,
    tipo       VARCHAR(20) NOT NULL CHECK (tipo IN ('CRIADA', 'IMPORTADA')),
    apelido    VARCHAR(100),
    CONSTRAINT uk_carteira_usuario_endereco UNIQUE (usuario_id, endereco)
);

CREATE UNIQUE INDEX uk_carteira_endereco_lower ON carteira (LOWER(endereco));

CREATE TABLE saldo (
    id          BIGSERIAL      PRIMARY KEY,
    carteira_id BIGINT         NOT NULL REFERENCES carteira (id) ON DELETE CASCADE,
    ativo       VARCHAR(20)    NOT NULL DEFAULT 'ETH',
    valor_eth   NUMERIC(38,18) NOT NULL CHECK (valor_eth >= 0),
    data_hora   TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE TABLE transacao (
    id                 BIGSERIAL      PRIMARY KEY,
    carteira_origem_id BIGINT         NOT NULL REFERENCES carteira (id) ON DELETE CASCADE,
    endereco_destino   VARCHAR(42)    NOT NULL,
    valor_eth          NUMERIC(38,18) NOT NULL CHECK (valor_eth > 0),
    hash               VARCHAR(66)    UNIQUE,
    status             VARCHAR(20)    NOT NULL DEFAULT 'PENDENTE' CHECK (status IN ('PENDENTE', 'CONFIRMADA', 'FALHA')),
    data_hora          TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE TABLE criptomoeda (
    id      BIGSERIAL    PRIMARY KEY,
    simbolo VARCHAR(20)  NOT NULL UNIQUE,
    nome    VARCHAR(100) NOT NULL
);

CREATE TABLE preco_historico (
    id             BIGSERIAL      PRIMARY KEY,
    criptomoeda_id BIGINT         NOT NULL REFERENCES criptomoeda (id),
    preco          NUMERIC(20,8)  NOT NULL CHECK (preco >= 0),
    data_hora      TIMESTAMP      NOT NULL DEFAULT now()
);

CREATE TABLE movimentacao_fiat (
    id         BIGSERIAL     PRIMARY KEY,
    usuario_id BIGINT        NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    valor      NUMERIC(20,2) NOT NULL CHECK (valor > 0),
    natureza   VARCHAR(20)   NOT NULL CHECK (natureza IN ('APORTE', 'RETIRADA')),
    data_hora  TIMESTAMP     NOT NULL DEFAULT now()
);

CREATE TABLE favorito (
    id             BIGSERIAL PRIMARY KEY,
    usuario_id     BIGINT    NOT NULL REFERENCES usuario (id) ON DELETE CASCADE,
    criptomoeda_id BIGINT    NOT NULL REFERENCES criptomoeda (id),
    CONSTRAINT uk_favorito_usuario_criptomoeda UNIQUE (usuario_id, criptomoeda_id)
);
