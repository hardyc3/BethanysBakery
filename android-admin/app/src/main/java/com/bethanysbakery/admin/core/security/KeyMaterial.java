package com.bethanysbakery.admin.core.security;

public final class KeyMaterial {
    public final String publicKeyPem;
    public final String csrPem;

    public KeyMaterial(String publicKeyPem, String csrPem) {
        this.publicKeyPem = publicKeyPem;
        this.csrPem = csrPem;
    }
}
