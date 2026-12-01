-- Dados iniciais de exemplo para o banco tatuwallet_aps

INSERT INTO criptomoeda (simbolo, nome)
VALUES
    ('ETH', 'Ethereum'),
    ('BTC', 'Bitcoin'),
    ('USDT', 'Tether')
ON CONFLICT (simbolo) DO NOTHING;
