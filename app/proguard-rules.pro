# R8 is enabled for release. Keep these rules deliberately narrow: broad
# package-wide -keep rules prevent most shrinking and increase APK size.

# Preserve useful (but small) source locations in crash stack traces.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization 1.7.3 rules (common.pro + r8.pro).
# Keep generated serializer entry points/metadata without keeping every DTO or
# preventing obfuscation of model names and fields.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}

-if @kotlinx.serialization.Serializable class ** {
    static **$* *;
}
-keepclassmembers class <2>$<3> {
    kotlinx.serialization.KSerializer serializer(...);
}

-if @kotlinx.serialization.Serializable class ** {
    public static ** INSTANCE;
}
-keepclassmembers class <1> {
    public static <1> INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}

# In R8 full mode, retain the Serializable annotation while still allowing the
# class itself to be shrunk, optimized, and obfuscated.
-if @kotlinx.serialization.Serializable class **
-keep,allowshrinking,allowoptimization,allowobfuscation,allowaccessmodification class <1>

# Prevent a descriptor optimization issue in generated kotlinx serializers.
-keepclassmembers public class **$$serializer {
    private ** descriptor;
}
-dontnote kotlinx.serialization.**
-dontwarn kotlinx.serialization.internal.ClassValueReferences

# Room loads this generated class by the `${databaseClass}_Impl` naming
# convention. Keep its name and implementation so database startup/migrations
# work in a minified release. Its referenced DAO implementations stay reachable.
-keep class com.hydro.salimvand.data.local.AppDatabase_Impl { *; }

# WorkManager persists this worker's fully-qualified class name in its database.
# Keep the name stable across releases and retain its reflective constructor.
-keep class com.hydro.salimvand.sync.SyncWorker { *; }
