package org.vander.android.vinylify.security

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore

/**
 * Chiffrement d'un jeton. Une interface étroite entre [EncryptedTokenStore] et Tink : le store se
 * teste sur la JVM avec un faux chiffre, sans Keystore ni appareil.
 *
 * Les deux méthodes lèvent [GeneralSecurityException] quand l'opération est impossible
 * (déchiffrement d'un contenu altéré ou chiffré avec une autre clé).
 */
interface TokenCipher {
    @Throws(GeneralSecurityException::class)
    fun encrypt(plain: ByteArray): ByteArray

    @Throws(GeneralSecurityException::class)
    fun decrypt(encrypted: ByteArray): ByteArray
}

/**
 * AES-256-GCM par Tink, avec une clé maître dans l'Android Keystore.
 *
 * Deux niveaux de clé, c'est le schéma que Tink recommande : un *keyset* AES-GCM chiffre les
 * données, et ce keyset est lui-même conservé chiffré dans des SharedPreferences par une clé
 * maître qui, elle, ne sort jamais du Keystore (matériel sécurisé quand l'appareil en a un).
 * Copier les fichiers de l'application ne suffit donc pas à lire le jeton.
 *
 * [ASSOCIATED_DATA] lie le chiffré à son usage : un contenu chiffré pour autre chose avec la même
 * clé ne se déchiffre pas ici.
 *
 * Si le keyset ne peut plus être ouvert (clé maître absente du Keystore après une restauration
 * ou une migration, fichier abîmé), il est jeté avec sa clé maître et recréé : le jeton qu'il
 * protégeait était de toute façon illisible, l'utilisateur se reconnecte. Sans cela, le keyset
 * resterait chiffré par une clé disparue et plus aucune connexion ne pourrait être enregistrée.
 */
class TinkTokenCipher(
    private val context: Context,
) : TokenCipher {
    private val aead: Aead by lazy {
        AeadConfig.register()
        try {
            openAead()
        } catch (e: GeneralSecurityException) {
            resetKeys()
            openAead()
        } catch (e: IOException) {
            resetKeys()
            openAead()
        }
    }

    private fun openAead(): Aead =
        AndroidKeysetManager
            .Builder()
            .withSharedPref(context, KEYSET_NAME, KEYSET_PREFS)
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri(MASTER_KEY_URI)
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)

    /** Oublie le keyset et sa clé maître ; la prochaine ouverture en crée de nouveaux. */
    private fun resetKeys() {
        context.deleteSharedPreferences(KEYSET_PREFS)
        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(MASTER_KEY_ALIAS)
        }
    }

    override fun encrypt(plain: ByteArray): ByteArray = aead.encrypt(plain, ASSOCIATED_DATA)

    override fun decrypt(encrypted: ByteArray): ByteArray = aead.decrypt(encrypted, ASSOCIATED_DATA)

    companion object {
        internal const val KEYSET_PREFS = "vinylotech_keyset_prefs"
        private const val KEYSET_NAME = "spotify_token_keyset"
        private const val MASTER_KEY_ALIAS = "vinylotech_token_master_key"
        private const val MASTER_KEY_URI = "android-keystore://$MASTER_KEY_ALIAS"
        private val ASSOCIATED_DATA = "vinylotech.spotify.token.v1".encodeToByteArray()
    }
}
