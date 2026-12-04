# CineList ProGuard / R8 Production Rules (Seguro para Room, Gson, Firestore, Hilt, Retrofit, WebRTC e Ktor)

# Rastreio de stacktrace seguro e metadados Kotlin/Gson
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keep class kotlin.Metadata { *; }

# Preserva integralmente classes e modelos do CineList (evita qualquer falha em Firestore, Gson, Room, Hilt ou Compose)
-keep class com.example.cinelist.** { *; }

# Preserva anotações e tipos do Gson
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.TypeAdapter
-keep class * extends com.google.gson.TypeAdapterFactory
-keep class * extends com.google.gson.JsonSerializer
-keep class * extends com.google.gson.JsonDeserializer

# Retrofit 2
-keepclassmembers,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }

# OkHttp e Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

# Room Database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Firebase & Google Play Services
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-keep class com.google.firebase.** { *; }

# Dagger / Hilt
-dontwarn dagger.hilt.**
-dontwarn dagger.**

# WebRTC (CineParty voz em tempo real)
-keep class org.webrtc.** { *; }
-keep class io.getstream.** { *; }
-dontwarn org.webrtc.**
-dontwarn io.getstream.**

# Ktor & Kotlinx Serialization (módulo :shared)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.cinelist.shared.**$$serializer { *; }
-keepclassmembers class com.example.cinelist.shared.** {
    *** Companion;
}
-dontwarn io.ktor.**
-dontwarn kotlinx.serialization.**
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**
