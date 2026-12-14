# Les AAR Spotify embarquent leurs propres règles consommateur.
-keep class com.spotify.** { *; }
-dontwarn com.spotify.**

# Crashlytics : numéros de ligne et noms d'exception exploitables dans les rapports.
-keepattributes SourceFile,LineNumberTable
-keep public class * extends java.lang.Exception

# --- Obfuscation maximale (R8, mode complet) -------------------------------------------------
# Tous les noms de classes, méthodes et champs sont renommés, et les paquets aplatis à la racine.
-repackageclasses ''
-allowaccessmodification
-overloadaggressively

# Le mapping.txt est envoyé à Crashlytics par le plugin : le nom du fichier source peut être masqué.
-renamesourcefileattribute SourceFile

# Supprime les logs verbeux de la release.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
