-- Base da aplicação: usuários, empresas (multiempresa), vínculo entre os dois, cofre de certificados e auditoria.

create table usuario (
    id             bigserial primary key,
    login          varchar(60)  not null unique,
    nome           varchar(120) not null,
    senha_hash     varchar(100) not null,
    administrador  boolean      not null default false,
    ativo          boolean      not null default true,
    criado_em      timestamptz  not null default now()
);

create table empresa (
    id                 bigserial primary key,
    cnpj               varchar(14)  not null unique,
    razao_social       varchar(60)  not null,
    nome_fantasia      varchar(60),
    inscricao_estadual varchar(14)  not null,
    -- Código de regime tributário: 1 Simples Nacional, 4 MEI.
    crt                smallint     not null default 1,
    logradouro         varchar(60)  not null,
    numero             varchar(60)  not null,
    complemento        varchar(60),
    bairro             varchar(60)  not null,
    codigo_municipio   varchar(7)   not null,
    municipio          varchar(60)  not null,
    uf                 char(2)      not null,
    cep                varchar(8)   not null,
    telefone           varchar(14),
    -- tpAmb: 1 produção, 2 homologação.
    ambiente           smallint     not null default 2,
    ativa              boolean      not null default true,
    criado_em          timestamptz  not null default now()
);

-- Empresas que cada usuário pode acessar (o administrador acessa todas).
create table usuario_empresa (
    usuario_id bigint not null references usuario (id) on delete cascade,
    empresa_id bigint not null references empresa (id) on delete cascade,
    primary key (usuario_id, empresa_id)
);

-- Certificado A1 da empresa, cifrado (envelope): o .pfx e a senha são cifrados com uma chave de dados (AES-GCM),
-- que é cifrada com a chave mestra da aplicação (fora do banco).
create table certificado (
    id                   bigserial primary key,
    empresa_id           bigint       not null references empresa (id),
    titular              varchar(300) not null,
    cnpj                 varchar(14)  not null,
    emissor              varchar(500) not null,
    valido_desde         timestamptz  not null,
    valido_ate           timestamptz  not null,
    pfx_cifrado          bytea        not null,
    senha_cifrada        bytea        not null,
    chave_cifrada        bytea        not null,
    ativo                boolean      not null default true,
    criado_em            timestamptz  not null default now(),
    criado_por           bigint references usuario (id)
);

-- Só um certificado ativo por empresa.
create unique index certificado_ativo_por_empresa on certificado (empresa_id) where ativo;

create table auditoria (
    id          bigserial primary key,
    empresa_id  bigint references empresa (id),
    usuario_id  bigint references usuario (id),
    acao        varchar(60) not null,
    detalhe     text,
    em          timestamptz not null default now()
);

create index auditoria_empresa on auditoria (empresa_id, em desc);
