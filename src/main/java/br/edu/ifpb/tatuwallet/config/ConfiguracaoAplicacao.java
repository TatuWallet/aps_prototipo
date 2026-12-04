package br.edu.ifpb.tatuwallet.config;

import java.nio.file.Path;
import java.net.URI;
import java.util.Map;

/** Configuração imutável de endpoints e caminhos; não abre conexões nem cria diretórios. */
public final class ConfiguracaoAplicacao {
    private static final String DB_URL_DESENVOLVIMENTO = "jdbc:postgresql://localhost:5433/tatuwallet_aps";
    private static final String DB_USER_DESENVOLVIMENTO = "postgres";
    private static final String DB_PASSWORD_DESENVOLVIMENTO = "tatu123";
    private static final String ANVIL_DESENVOLVIMENTO = "http://127.0.0.1:8545";
    private static final String DB_URL_PORTABLE = "jdbc:postgresql://127.0.0.1:15433/tatuwallet_portable";
    private static final String ANVIL_PORTABLE = "http://127.0.0.1:18545";

    private final ModoExecucao modo;
    private final String jdbcUrl;
    private final String usuarioPostgres;
    private final String senhaPostgres;
    private final String anvilUrl;
    private final Path diretorioBase;

    private ConfiguracaoAplicacao(ModoExecucao modo, String jdbcUrl, String usuarioPostgres,
                                  String senhaPostgres, String anvilUrl, Path diretorioBase) {
        this.modo = modo;
        this.jdbcUrl = jdbcUrl;
        this.usuarioPostgres = usuarioPostgres;
        this.senhaPostgres = senhaPostgres;
        this.anvilUrl = anvilUrl;
        this.diretorioBase = diretorioBase;
    }

    public static ConfiguracaoAplicacao carregar() {
        return carregar(System.getProperties(), System.getenv(), Path.of("."));
    }

    public static boolean exigeInicializadorPortatil() {
        return exigeInicializadorPortatil(System.getProperties(), System.getenv());
    }

    static boolean exigeInicializadorPortatil(Map<?, ?> propriedades, Map<String, String> ambiente) {
        return "true".equals(propriedades.get("tatuwallet.packaged"))
                && !("1".equals(ambiente.get("TATUWALLET_SERVICES_READY"))
                && "portable".equals(valor(propriedades, ambiente, "TATUWALLET_MODE", "development")));
    }

    static ConfiguracaoAplicacao carregar(Map<?, ?> propriedades, Map<String, String> ambiente, Path diretorioAtual) {
        if (exigeInicializadorPortatil(propriedades, ambiente)) {
            throw new IllegalArgumentException("Abra o Tatu Wallet pelo executável na raiz da distribuição.");
        }
        ModoExecucao modo = ModoExecucao.parse(valor(propriedades, ambiente, "TATUWALLET_MODE", "development"));

        String jdbcPadrao = modo == ModoExecucao.PORTABLE ? DB_URL_PORTABLE : DB_URL_DESENVOLVIMENTO;
        String anvilPadrao = modo == ModoExecucao.PORTABLE ? ANVIL_PORTABLE : ANVIL_DESENVOLVIMENTO;
        String usuarioPadrao = modo == ModoExecucao.PORTABLE ? null : DB_USER_DESENVOLVIMENTO;
        String senhaPadrao = modo == ModoExecucao.PORTABLE ? null : DB_PASSWORD_DESENVOLVIMENTO;

        String jdbc = valor(propriedades, ambiente, "DB_URL", jdbcPadrao);
        String usuario = valor(propriedades, ambiente, "DB_USER", usuarioPadrao);
        String senha = valor(propriedades, ambiente, "DB_PASSWORD", senhaPadrao);
        String anvil = valor(propriedades, ambiente, "ANVIL_URL", anvilPadrao);
        String base = valor(propriedades, ambiente, "TATUWALLET_DATA_DIR", null);
        if (modo == ModoExecucao.PORTABLE) {
            if (usuario == null || senha == null) {
                throw new IllegalArgumentException(
                        "Modo portable requer DB_USER e DB_PASSWORD via propriedade de sistema ou variável de ambiente.");
            }
            if (!jdbcLoopback(jdbc)) {
                throw new IllegalArgumentException("Modo portable exige URL JDBC PostgreSQL em loopback local.");
            }
            if (jdbcDatabase(jdbc).equalsIgnoreCase("tatuwallet_aps")
                    || jdbcDatabase(jdbc).equalsIgnoreCase("tatuwallet_test")) {
                throw new IllegalArgumentException("Modo portable não pode usar banco de desenvolvimento ou testes.");
            }
            if (!anvilPortableLocal(anvil)) {
                throw new IllegalArgumentException("Modo portable exige URL HTTP de Anvil em loopback e distinta dos serviços dev/teste.");
            }
        }

        Path diretorio = base != null ? Path.of(base)
                : modo == ModoExecucao.PORTABLE ? resolverDiretorioPadrao(ambiente) : diretorioAtual;
        return new ConfiguracaoAplicacao(modo, jdbc, usuario, senha, anvil, diretorio);
    }

    private static String jdbcDatabase(String jdbc) {
        String prefixo = "jdbc:postgresql:";
        if (!jdbc.regionMatches(true, 0, prefixo, 0, prefixo.length())) return "";
        try {
            String url = jdbc.substring(prefixo.length());
            URI uri = URI.create(url.startsWith("//") ? "http:" + url : "http://localhost" + url);
            String path = uri.getPath();
            return path == null ? "" : path.substring(path.lastIndexOf('/') + 1);
        } catch (IllegalArgumentException erro) {
            return "";
        }
    }

    private static boolean jdbcLoopback(String jdbc) {
        String prefixo = "jdbc:postgresql:";
        if (!jdbc.regionMatches(true, 0, prefixo, 0, prefixo.length())) return false;
        try {
            URI uri = URI.create("http:" + jdbc.substring(prefixo.length()));
            return uri.getHost() != null && isLoopback(uri.getHost()) && uri.getPort() > 0;
        } catch (IllegalArgumentException erro) {
            return false;
        }
    }

    private static boolean anvilPortableLocal(String url) {
        try {
            URI uri = URI.create(url);
            return "http".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null
                    && isLoopback(uri.getHost()) && uri.getPort() > 0
                    && uri.getPort() != 8545 && uri.getPort() != 8546;
        } catch (IllegalArgumentException erro) {
            return false;
        }
    }

    private static boolean isLoopback(String host) {
        String normalizado = host.toLowerCase(java.util.Locale.ROOT);
        return normalizado.equals("localhost") || normalizado.equals("::1")
                || normalizado.equals("127.0.0.1");
    }

    private static Path resolverDiretorioPadrao(Map<String, String> ambiente) {
        String localAppData = ambiente.get("LOCALAPPDATA");
        if (localAppData != null && !localAppData.isBlank()) {
            return Path.of(localAppData).resolve("TatuWallet");
        }

        String xdgDataHome = ambiente.get("XDG_DATA_HOME");
        if (xdgDataHome != null && !xdgDataHome.isBlank()) {
            Path xdg = Path.of(xdgDataHome);
            if (!xdg.isAbsolute()) {
                throw new IllegalArgumentException("XDG_DATA_HOME deve ser um caminho absoluto.");
            }
            return xdg.resolve("tatuwallet");
        }

        String home = ambiente.get("HOME");
        if (home != null && !home.isBlank()) {
            return Path.of(home).resolve(".local").resolve("share").resolve("tatuwallet");
        }
        throw new IllegalArgumentException(
                "Diretório de dados do usuário indisponível; configure TATUWALLET_DATA_DIR.");
    }

    private static String valor(Map<?, ?> propriedades, Map<String, String> ambiente, String chave, String padrao) {
        Object propriedade = propriedades.get(chave);
        if (propriedade != null && !propriedade.toString().isBlank()) return propriedade.toString().trim();
        String env = ambiente.get(chave);
        if (env != null && !env.isBlank()) return env.trim();
        return padrao;
    }

    public ModoExecucao getModo() { return modo; }
    public String getJdbcUrl() { return jdbcUrl; }
    public String getUsuarioPostgres() { return usuarioPostgres; }
    public String getSenhaPostgres() { return senhaPostgres; }
    public String getAnvilUrl() { return anvilUrl; }
    public Path getDiretorioBase() { return diretorioBase; }
    public Path getDiretorioConfig() { return diretorioBase.resolve("config"); }
    public Path getDiretorioDados() { return diretorioBase.resolve("data"); }
    public Path getDiretorioPostgres() { return getDiretorioDados().resolve("postgres"); }
    public Path getDiretorioAnvil() { return getDiretorioDados().resolve("anvil"); }
    public Path getDiretorioLogs() { return diretorioBase.resolve("logs"); }

    @Override public String toString() {
        return "ConfiguracaoAplicacao{modo=" + modo + ", jdbcUrl='" + jdbcUrl
                + "', usuarioPostgres='" + usuarioPostgres + "', anvilUrl='" + anvilUrl
                + "', diretorioBase='" + diretorioBase + "'}";
    }
}
