package br.edu.ifpb.tatuwallet.blockchain;

import com.google.gson.Gson;

import java.net.http.HttpClient;

/**
 * Cliente HTTP JSON-RPC para comunicação com o nó local Anvil.
 */
public class AnvilClient {

    private final HttpClient httpClient;
    private final Gson gson;
    private final String rpcUrl;

    public AnvilClient(String rpcUrl) {
        this.rpcUrl = rpcUrl;
        this.httpClient = HttpClient.newHttpClient();
        this.gson = new Gson();
    }

    public String getRpcUrl() {
        return rpcUrl;
    }
}
