# Regras ProGuard/R8 do Bússola Acessível.

# kotlinx.serialization — mantém serializadores gerados para os DTOs da API do GitHub
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class br.org.bussolaacessivel.**$$serializer { *; }
-keepclassmembers class br.org.bussolaacessivel.** {
    *** Companion;
}
-keepclasseswithmembers class br.org.bussolaacessivel.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# WorkManager (worker instanciado por reflexão)
-keep class br.org.bussolaacessivel.updates.UpdateWorker { *; }
