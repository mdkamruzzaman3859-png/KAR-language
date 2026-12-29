# Services and activities named in the manifest are kept automatically.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keep class com.aether.assistant.data.Item { *; }
-keepattributes Signature
