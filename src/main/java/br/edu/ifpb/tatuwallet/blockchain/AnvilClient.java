package br.edu.ifpb.tatuwallet.blockchain;

import br.edu.ifpb.tatuwallet.exception.AnvilIndisponivelException;
import br.edu.ifpb.tatuwallet.exception.BlockchainException;
import br.edu.ifpb.tatuwallet.exception.RpcException;
import br.edu.ifpb.tatuwallet.model.StatusTransacao;
import br.edu.ifpb.tatuwallet.util.ValidadorEndereco;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cliente HTTP JSON-RPC para comunicação com o nó local Anvil.
 */
public class AnvilClient {

    private static final String DEFAULT_URL = "http://127.0.0.1:8545";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final HttpClient httpClient;
    private final Gson gson;
    private final String rpcUrl;
    private final URI rpcUri;
    private final AtomicLong requestId = new AtomicLong(0);

    public AnvilClient() {
        this(resolverUrl());
    }

    public AnvilClient(String rpcUrl) {
        if (rpcUrl == null || rpcUrl.isBlank()) {
            throw new IllegalArgumentException("A URL do Anvil não pode ser nula ou vazia.");
        }
        this.rpcUrl = rpcUrl;
        this.rpcUri = URI.create(rpcUrl);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .build();
        this.gson = new Gson();
    }

    public String getRpcUrl() {
        return rpcUrl;
    }

    public boolean estaDisponivel() {
        try {
            chamarRpc("eth_blockNumber", List.of());
            return true;
        } catch (BlockchainException e) {
            return false;
        }
    }

    public List<String> listarContas() {
        JsonElement result = chamarRpc("eth_accounts", List.of());
        JsonArray array = result.getAsJsonArray();
        List<String> contas = new ArrayList<>(array.size());
        for (JsonElement elem : array) {
            contas.add(elem.getAsString());
        }
        return contas;
    }

    public BigInteger obterSaldoWei(String endereco) {
        String enderecoNormalizado = ValidadorEndereco.normalizar(endereco);
        JsonElement result = chamarRpc("eth_getBalance", List.of(enderecoNormalizado, "latest"));
        return ConversorUnidades.hexParaBigInteger(result.getAsString());
    }

    public BigDecimal obterSaldoEth(String endereco) {
        return ConversorUnidades.weiParaEth(obterSaldoWei(endereco));
    }

    public String enviarTransacao(String origem, String destino, BigDecimal valorEth) {
        String origemNormalizada = ValidadorEndereco.normalizar(origem);
        String destinoNormalizado = ValidadorEndereco.normalizar(destino);
        BigInteger valorWei = ConversorUnidades.ethParaWei(valorEth);

        Map<String, String> tx = new LinkedHashMap<>();
        tx.put("from", origemNormalizada);
        tx.put("to", destinoNormalizado);
        tx.put("value", ConversorUnidades.bigIntegerParaHex(valorWei));

        JsonElement result = chamarRpc("eth_sendTransaction", List.of(tx));
        return result.getAsString();
    }

    public Optional<ReciboTransacao> obterRecibo(String hash) {
        if (hash == null || hash.isBlank()) {
            throw new IllegalArgumentException("O hash da transação não pode ser nulo ou vazio.");
        }
        JsonElement result = chamarRpc("eth_getTransactionReceipt", List.of(hash));
        if (result == null || result.isJsonNull()) {
            return Optional.empty();
        }

        JsonObject obj = result.getAsJsonObject();
        String txHash = obj.has("transactionHash") && !obj.get("transactionHash").isJsonNull()
                ? obj.get("transactionHash").getAsString()
                : hash;
        StatusTransacao status = mapearStatusRecibo(obj);
        BigInteger numeroBloco = obj.has("blockNumber") && !obj.get("blockNumber").isJsonNull()
                ? ConversorUnidades.hexParaBigInteger(obj.get("blockNumber").getAsString())
                : null;

        return Optional.of(new ReciboTransacao(txHash, status, numeroBloco));
    }

    private StatusTransacao mapearStatusRecibo(JsonObject recibo) {
        if (!recibo.has("status") || recibo.get("status").isJsonNull()) {
            return StatusTransacao.PENDENTE;
        }
        String statusHex = recibo.get("status").getAsString();
        if ("0x1".equalsIgnoreCase(statusHex)) {
            return StatusTransacao.CONFIRMADA;
        }
        if ("0x0".equalsIgnoreCase(statusHex)) {
            return StatusTransacao.FALHA;
        }
        throw new BlockchainException("Status de recibo desconhecido: " + statusHex);
    }

    private JsonElement chamarRpc(String metodo, List<Object> params) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("jsonrpc", "2.0");
        payload.put("method", metodo);
        payload.put("params", params);
        payload.put("id", requestId.incrementAndGet());

        String corpoJson = gson.toJson(payload);
        HttpRequest request = HttpRequest.newBuilder(rpcUri)
                .timeout(TIMEOUT)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(corpoJson))
                .build();

        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AnvilIndisponivelException("Chamada ao Anvil interrompida: " + rpcUrl, e);
        } catch (IOException e) {
            throw new AnvilIndisponivelException("Não foi possível conectar ao nó Anvil em " + rpcUrl, e);
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new AnvilIndisponivelException(
                    "Resposta HTTP inesperada do nó Anvil (" + response.statusCode() + ") em " + rpcUrl
            );
        }

        JsonObject jsonResponse;
        try {
            jsonResponse = JsonParser.parseString(response.body()).getAsJsonObject();
        } catch (JsonSyntaxException | IllegalStateException e) {
            throw new BlockchainException("Resposta JSON inválida recebida do Anvil: " + response.body(), e);
        }

        if (jsonResponse.has("error") && !jsonResponse.get("error").isJsonNull()) {
            JsonObject err = jsonResponse.getAsJsonObject("error");
            int codigo = err.has("code") && !err.get("code").isJsonNull() ? err.get("code").getAsInt() : -1;
            String msg = err.has("message") && !err.get("message").isJsonNull()
                    ? err.get("message").getAsString()
                    : "Erro JSON-RPC sem mensagem";
            throw new RpcException(codigo, msg);
        }

        return jsonResponse.get("result");
    }

    private static String resolverUrl() {
        String prop = System.getProperty("ANVIL_URL");
        if (prop != null && !prop.isBlank()) {
            return prop;
        }
        String env = System.getenv("ANVIL_URL");
        if (env != null && !env.isBlank()) {
            return env;
        }
        return DEFAULT_URL;
    }
}
