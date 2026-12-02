# Les AAR Spotify embarquent leurs propres règles consommateur.
-keep class com.spotify.** { *; }
-dontwarn com.spotify.**

# --- Obfuscation maximale (R8, mode complet) -------------------------------------------------
# Tous les noms de classes, méthodes et champs sont renommés, et les paquets aplatis à la racine.
-repackageclasses ''
-allowaccessmodification
-overloadaggressively

# Les stack traces restent exploitables dans Crashlytics (le mapping.txt est envoyé par le plugin) :
# on garde les numéros de ligne, mais le nom du fichier source est masqué.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Supprime les logs verbeux de la release.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
