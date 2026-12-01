--
-- PostgreSQL database dump
--

\restrict UOjDeT3oIBlI2Tv2hxRGWR7jyjAyxbPMixdkkNscpfWVYUez7BXFDlTKkbBiVqm

-- Dumped from database version 18.7 (Debian 18.7-1.pgdg13+2)
-- Dumped by pg_dump version 18.7 (Debian 18.7-1.pgdg13+2)

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: carteira; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.carteira (
    id bigint CONSTRAINT carteira_id_carteira_not_null NOT NULL,
    nome character varying(100) CONSTRAINT carteira_nome_carteira_not_null NOT NULL,
    saldo_fiat numeric(20,2) DEFAULT 1000.00 NOT NULL,
    id_usuario uuid NOT NULL,
    endereco character varying(128) NOT NULL,
    data_criacao timestamp with time zone DEFAULT now() NOT NULL,
    tipo character varying(20) DEFAULT 'SELF_CUSTODY'::character varying NOT NULL,
    verified boolean DEFAULT false NOT NULL,
    rede character varying(20) NOT NULL,
    versao bigint DEFAULT 0 NOT NULL,
    CONSTRAINT carteira_saldo_fiat_check CHECK ((saldo_fiat >= (0)::numeric)),
    CONSTRAINT carteira_tipo_check CHECK (((tipo)::text = ANY (ARRAY[('SELF_CUSTODY'::character varying)::text, ('IMPORTADA'::character varying)::text, ('WATCH_ONLY'::character varying)::text])))
);


--
-- Name: carteira_id_carteira_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.carteira ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.carteira_id_carteira_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: criptomoeda; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.criptomoeda (
    id bigint CONSTRAINT criptomoeda_id_cripto_not_null NOT NULL,
    nome character varying(255) NOT NULL,
    simbolo character varying(255) NOT NULL,
    decimais smallint DEFAULT 18 NOT NULL,
    endereco_contrato character varying(42),
    ativa boolean DEFAULT true NOT NULL
);


--
-- Name: criptomoeda_id_cripto_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.criptomoeda ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.criptomoeda_id_cripto_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: movimentacao_fiat; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.movimentacao_fiat (
    id bigint CONSTRAINT movimentacao_fiat_id_movimentacao_not_null NOT NULL,
    id_carteira bigint NOT NULL,
    tipo character varying(10) NOT NULL,
    valor_fiat numeric(20,2) CONSTRAINT movimentacao_fiat_valor_not_null NOT NULL,
    status public.status_movimentacao_enum DEFAULT 'pendente'::public.status_movimentacao_enum NOT NULL,
    metodo character varying(100) NOT NULL,
    data timestamp with time zone DEFAULT now() NOT NULL,
    moeda_fiat character(3) DEFAULT 'BRL'::bpchar NOT NULL,
    id_transacao bigint NOT NULL,
    cotacao_usada numeric(20,8) NOT NULL,
    quantidade_wei bigint NOT NULL,
    CONSTRAINT movimentacao_fiat_conversao_check CHECK (((id_transacao IS NULL) = (cotacao_usada IS NULL))),
    CONSTRAINT movimentacao_fiat_cotacao_check CHECK (((cotacao_usada IS NULL) OR (cotacao_usada > (0)::numeric))),
    CONSTRAINT movimentacao_fiat_tipo_check CHECK (((tipo)::text = ANY (ARRAY[('COMPRA'::character varying)::text, ('VENDA'::character varying)::text]))),
    CONSTRAINT movimentacao_fiat_valor_check CHECK ((valor_fiat > (0)::numeric))
);


--
-- Name: movimentacao_fiat_id_movimentacao_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.movimentacao_fiat ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.movimentacao_fiat_id_movimentacao_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: preco_historico; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.preco_historico (
    id bigint CONSTRAINT preco_historico_id_preco_not_null NOT NULL,
    preco_brl numeric(18,2) CONSTRAINT preco_historico_preco_not_null NOT NULL,
    momento timestamp with time zone DEFAULT now() NOT NULL,
    id_cripto bigint NOT NULL,
    preco_usd numeric(20,8),
    coletado_em timestamp(6) with time zone NOT NULL,
    fonte character varying(255) NOT NULL,
    criptomoeda_id bigint NOT NULL,
    CONSTRAINT preco_historico_preco_check CHECK (((preco_brl > (0)::numeric) AND ((preco_usd IS NULL) OR (preco_usd > (0)::numeric))))
);


--
-- Name: preco_historico_id_preco_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.preco_historico ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.preco_historico_id_preco_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: saldo; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.saldo (
    id_carteira bigint NOT NULL,
    id_cripto bigint NOT NULL,
    id bigint NOT NULL,
    atualizado_em timestamp with time zone DEFAULT now() NOT NULL,
    quantidade_wei numeric(78,0) DEFAULT 0 NOT NULL,
    CONSTRAINT saldo_quantidade_wei_check CHECK ((quantidade_wei >= (0)::numeric))
);


--
-- Name: saldo_id_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.saldo ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.saldo_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: transacao; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.transacao (
    id bigint CONSTRAINT transacao_id_transacao_not_null NOT NULL,
    tipo public.tipo_transacao_enum NOT NULL,
    valor_unitario numeric NOT NULL,
    id_cripto bigint NOT NULL,
    id_carteira_origem bigint NOT NULL,
    id_carteira_destino bigint,
    hash character varying(255),
    valor_wei numeric(78,0) NOT NULL,
    nonce bigint,
    gas_price_wei numeric(78,0),
    gas_limit numeric(78,0),
    gas_usado numeric(78,0),
    block_number bigint,
    erro text,
    criada_em timestamp with time zone DEFAULT now() NOT NULL,
    minerada_em timestamp with time zone,
    status character varying(20) DEFAULT 'PENDENTE'::character varying NOT NULL,
    endereco_destino character varying(128),
    CONSTRAINT transacao_nonce_check CHECK (((nonce IS NULL) OR (nonce >= 0))),
    CONSTRAINT transacao_status_check CHECK (((status)::text = ANY (ARRAY[('PENDENTE'::character varying)::text, ('MINERADA'::character varying)::text, ('FALHA'::character varying)::text]))),
    CONSTRAINT transacao_valor_wei_check CHECK ((valor_wei >= (0)::numeric))
);


--
-- Name: transacao_id_transacao_seq; Type: SEQUENCE; Schema: public; Owner: -
--

ALTER TABLE public.transacao ALTER COLUMN id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME public.transacao_id_transacao_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- Name: usuario; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.usuario (
    id uuid DEFAULT gen_random_uuid() CONSTRAINT usuario_id_usuario_not_null NOT NULL,
    nome character varying(50) NOT NULL,
    email character varying(120) NOT NULL,
    data_cadastro timestamp with time zone DEFAULT now() NOT NULL,
    ativo boolean DEFAULT true NOT NULL,
    username character varying(30)
);


--
-- Name: carteira carteira_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.carteira
    ADD CONSTRAINT carteira_pkey PRIMARY KEY (id);


--
-- Name: carteira carteira_rede_endereco_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.carteira
    ADD CONSTRAINT carteira_rede_endereco_key UNIQUE (rede, endereco);


--
-- Name: criptomoeda criptomoeda_nome_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.criptomoeda
    ADD CONSTRAINT criptomoeda_nome_key UNIQUE (nome);


--
-- Name: criptomoeda criptomoeda_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.criptomoeda
    ADD CONSTRAINT criptomoeda_pkey PRIMARY KEY (id);


--
-- Name: criptomoeda criptomoeda_simbolo_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.criptomoeda
    ADD CONSTRAINT criptomoeda_simbolo_key UNIQUE (simbolo);


--
-- Name: movimentacao_fiat movimentacao_fiat_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimentacao_fiat
    ADD CONSTRAINT movimentacao_fiat_pkey PRIMARY KEY (id);


--
-- Name: preco_historico preco_historico_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.preco_historico
    ADD CONSTRAINT preco_historico_pkey PRIMARY KEY (id);


--
-- Name: saldo saldo_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.saldo
    ADD CONSTRAINT saldo_pkey PRIMARY KEY (id);


--
-- Name: transacao transacao_hash_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.transacao
    ADD CONSTRAINT transacao_hash_key UNIQUE (hash);


--
-- Name: transacao transacao_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.transacao
    ADD CONSTRAINT transacao_pkey PRIMARY KEY (id);


--
-- Name: preco_historico uk_preco; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.preco_historico
    ADD CONSTRAINT uk_preco UNIQUE (id_cripto, momento);


--
-- Name: saldo uk_saldo; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.saldo
    ADD CONSTRAINT uk_saldo UNIQUE (id_carteira, id_cripto);


--
-- Name: preco_historico ukjjouepl8dbw0j9apl4lwnir28; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.preco_historico
    ADD CONSTRAINT ukjjouepl8dbw0j9apl4lwnir28 UNIQUE (fonte);


--
-- Name: usuario usuario_email_key; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuario
    ADD CONSTRAINT usuario_email_key UNIQUE (email);


--
-- Name: usuario usuario_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.usuario
    ADD CONSTRAINT usuario_pkey PRIMARY KEY (id);


--
-- Name: idx_movfiat_carteira; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_movfiat_carteira ON public.movimentacao_fiat USING btree (id_carteira);


--
-- Name: idx_movfiat_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_movfiat_status ON public.movimentacao_fiat USING btree (status);


--
-- Name: idx_transacao_destino; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_transacao_destino ON public.transacao USING btree (id_carteira_destino);


--
-- Name: idx_transacao_origem; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_transacao_origem ON public.transacao USING btree (id_carteira_origem);


--
-- Name: idx_transacao_status; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_transacao_status ON public.transacao USING btree (status);


--
-- Name: movimentacao_fiat_transacao_key; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX movimentacao_fiat_transacao_key ON public.movimentacao_fiat USING btree (id_transacao) WHERE (id_transacao IS NOT NULL);


--
-- Name: usuario_username_key; Type: INDEX; Schema: public; Owner: -
--

CREATE UNIQUE INDEX usuario_username_key ON public.usuario USING btree (lower((username)::text)) WHERE (username IS NOT NULL);


--
-- Name: carteira carteira_id_usuario_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.carteira
    ADD CONSTRAINT carteira_id_usuario_fkey FOREIGN KEY (id_usuario) REFERENCES public.usuario(id) ON DELETE RESTRICT;


--
-- Name: preco_historico fkr4xpo0lx0frnmhve84dflor24; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.preco_historico
    ADD CONSTRAINT fkr4xpo0lx0frnmhve84dflor24 FOREIGN KEY (criptomoeda_id) REFERENCES public.criptomoeda(id);


--
-- Name: movimentacao_fiat movimentacao_fiat_id_carteira_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimentacao_fiat
    ADD CONSTRAINT movimentacao_fiat_id_carteira_fkey FOREIGN KEY (id_carteira) REFERENCES public.carteira(id);


--
-- Name: movimentacao_fiat movimentacao_fiat_id_transacao_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.movimentacao_fiat
    ADD CONSTRAINT movimentacao_fiat_id_transacao_fkey FOREIGN KEY (id_transacao) REFERENCES public.transacao(id);


--
-- Name: preco_historico preco_historico_id_cripto_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.preco_historico
    ADD CONSTRAINT preco_historico_id_cripto_fkey FOREIGN KEY (id_cripto) REFERENCES public.criptomoeda(id);


--
-- Name: saldo saldo_id_carteira_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.saldo
    ADD CONSTRAINT saldo_id_carteira_fkey FOREIGN KEY (id_carteira) REFERENCES public.carteira(id);


--
-- Name: saldo saldo_id_cripto_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.saldo
    ADD CONSTRAINT saldo_id_cripto_fkey FOREIGN KEY (id_cripto) REFERENCES public.criptomoeda(id);


--
-- Name: transacao transacao_id_carteira_destino_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.transacao
    ADD CONSTRAINT transacao_id_carteira_destino_fkey FOREIGN KEY (id_carteira_destino) REFERENCES public.carteira(id);


--
-- Name: transacao transacao_id_carteira_origem_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.transacao
    ADD CONSTRAINT transacao_id_carteira_origem_fkey FOREIGN KEY (id_carteira_origem) REFERENCES public.carteira(id);


--
-- Name: transacao transacao_id_cripto_fkey; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.transacao
    ADD CONSTRAINT transacao_id_cripto_fkey FOREIGN KEY (id_cripto) REFERENCES public.criptomoeda(id);


--
-- Name: carteira; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.carteira ENABLE ROW LEVEL SECURITY;

--
-- Name: criptomoeda; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.criptomoeda ENABLE ROW LEVEL SECURITY;

--
-- Name: movimentacao_fiat; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.movimentacao_fiat ENABLE ROW LEVEL SECURITY;

--
-- Name: preco_historico; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.preco_historico ENABLE ROW LEVEL SECURITY;

--
-- Name: saldo; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.saldo ENABLE ROW LEVEL SECURITY;

--
-- Name: transacao; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.transacao ENABLE ROW LEVEL SECURITY;

--
-- Name: usuario; Type: ROW SECURITY; Schema: public; Owner: -
--

ALTER TABLE public.usuario ENABLE ROW LEVEL SECURITY;

--
-- PostgreSQL database dump complete
--

\unrestrict UOjDeT3oIBlI2Tv2hxRGWR7jyjAyxbPMixdkkNscpfWVYUez7BXFDlTKkbBiVqm

