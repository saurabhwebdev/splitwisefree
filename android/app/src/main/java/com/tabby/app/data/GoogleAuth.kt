package com.tabby.app.data

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.tabby.app.BuildConfig

/** Optional "Sign in with Google" via Credential Manager. Tabby works fully without it. */
object GoogleAuth {
    data class Account(val email: String, val name: String?)

    val available get() = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    /** [activity] must be an Activity context so the account picker can show. */
    suspend fun signIn(activity: Context): Account {
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val result = CredentialManager.create(activity).getCredential(activity, GetCredentialRequest.Builder().addCredentialOption(option).build())
        val cred = result.credential
        require(cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Unexpected credential" }
        val g = GoogleIdTokenCredential.createFrom(cred.data)
        return Account(g.id, g.displayName)
    }

    suspend fun signOut(ctx: Context) { runCatching { CredentialManager.create(ctx).clearCredentialState(ClearCredentialStateRequest()) } }
}
