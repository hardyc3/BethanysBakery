# Gson uses annotations and generic signatures for Retrofit model conversion.
-keepattributes *Annotation*, Signature, Exceptions
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# BouncyCastle provider is loaded reflectively for CSR signing.
-keep class org.bouncycastle.jce.provider.BouncyCastleProvider { *; }
-keep class org.bouncycastle.openssl.jcajce.JcaPEMWriter { *; }
