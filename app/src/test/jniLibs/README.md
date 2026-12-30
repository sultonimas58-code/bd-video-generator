# Robolectric TLS provider stand-in

Robolectric installs Android's Conscrypt JCE provider when it starts. Conscrypt ships a native library only for linux-x86_64; on linux-aarch64 the provider fails to load and every Robolectric test stops. `libconscrypt_openjdk_jni-linux-aarch_64.so` is built from `conscrypt_stub.c`, which only satisfies the provider's native initialiser. The tests make no TLS connections, so no crypto call ever reaches it.

Rebuild:

```bash
J=/path/to/jdk/include
gcc -shared -fPIC -I$J -I$J/linux -o libconscrypt_openjdk_jni-linux-aarch_64.so conscrypt_stub.c
```
