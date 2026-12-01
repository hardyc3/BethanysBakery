package com.bethanysbakery.admin.core.network;

import java.net.Socket;
import java.security.Principal;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Arrays;

import javax.net.ssl.SSLEngine;
import javax.net.ssl.X509ExtendedKeyManager;

/**
 * Presents the Keystore-backed private key and the signed client certificate chain.
 * The private key never leaves Android Keystore; only a reference is held here.
 */
public final class ClientCertificateKeyManager extends X509ExtendedKeyManager {
    private final PrivateKey privateKey;
    private final X509Certificate[] certificateChain;
    private final String alias;

    public ClientCertificateKeyManager(PrivateKey privateKey, X509Certificate[] certificateChain) {
        this(privateKey, certificateChain, "device_key");
    }

    public ClientCertificateKeyManager(PrivateKey privateKey, X509Certificate[] certificateChain, String alias) {
        this.privateKey = privateKey;
        this.certificateChain = certificateChain;
        this.alias = alias;
    }

    @Override
    public String[] getClientAliases(String keyType, Principal[] issuers) {
        return supports(keyType) ? new String[]{alias} : new String[0];
    }

    @Override
    public String chooseClientAlias(String[] keyType, Principal[] issuers, Socket socket) {
        return anySupported(keyType) ? alias : null;
    }

    @Override
    public String[] getServerAliases(String keyType, Principal[] issuers) {
        return new String[0];
    }

    @Override
    public String chooseServerAlias(String keyType, Principal[] issuers, Socket socket) {
        return null;
    }

    @Override
    public X509Certificate[] getCertificateChain(String alias) {
        if (!this.alias.equals(alias)) return null;
        return Arrays.copyOf(certificateChain, certificateChain.length);
    }

    @Override
    public PrivateKey getPrivateKey(String alias) {
        return this.alias.equals(alias) ? privateKey : null;
    }

    @Override
    public String chooseEngineClientAlias(String[] keyType, Principal[] issuers, SSLEngine engine) {
        return anySupported(keyType) ? alias : null;
    }

    @Override
    public String chooseEngineServerAlias(String keyType, Principal[] issuers, SSLEngine engine) {
        return null;
    }

    private static boolean anySupported(String[] keyTypes) {
        if (keyTypes == null) return false;
        return Arrays.stream(keyTypes).anyMatch(ClientCertificateKeyManager::supports);
    }

    private static boolean supports(String keyType) {
        return "EC".equalsIgnoreCase(keyType) || "RSA".equalsIgnoreCase(keyType);
    }
}
