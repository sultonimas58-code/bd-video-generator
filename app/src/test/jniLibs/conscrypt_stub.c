/* Minimal stand-in for conscrypt's JNI library, used only by Robolectric tests
 * on linux-aarch64 where the original ships no binary. It satisfies the
 * provider's native initialiser; the tests make no TLS connections. */
#include <jni.h>

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *reserved) {
    (void)vm;
    (void)reserved;
    return JNI_VERSION_1_6;
}

JNIEXPORT void JNICALL Java_org_conscrypt_NativeCrypto_clinit(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
}

/* NativeCrypto reads the OpenSSL cipher names once at class init; an empty list is enough here. */
JNIEXPORT jobjectArray JNICALL Java_org_conscrypt_NativeCrypto_get_1cipher_1names(JNIEnv *env, jclass cls, jstring filter) {
    (void)filter;
    jclass stringClass = (*env)->FindClass(env, "java/lang/String");
    return (*env)->NewObjectArray(env, 0, stringClass, NULL);
}

JNIEXPORT jint JNICALL Java_org_conscrypt_NativeCrypto_EVP_1has_1aes_1hardware(JNIEnv *env, jclass cls) {
    (void)env;
    (void)cls;
    return 1;
}
