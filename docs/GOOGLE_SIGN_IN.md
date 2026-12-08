# Google sign-in (optional)

Tabby works fully without an account. Google sign-in only fills in your name and email and shows which account you use. It uses Android Credential Manager.

The button says "Not set up in this build" until a Web client ID is configured.

## Set it up

1. In Google Cloud Console, open (or create) a project and go to **APIs & Services → Credentials**.
2. Configure the OAuth consent screen (External, app name "Tabby").
3. Create an **OAuth client ID** of type **Android**:
   - Package name: `com.tabby.app`
   - SHA-1: from `./gradlew signingReport` (debug and release keys each need their own Android client).
4. Create an **OAuth client ID** of type **Web application**. Copy its client ID.
5. Add it to `android/local.properties` (git-ignored):

   ```
   tabby.googleWebClientId=1234567890-abc.apps.googleusercontent.com
   ```

6. Rebuild. The button now opens the Google account picker.

The ID token is not sent anywhere: Tabby has no server accounts. Only the email and display name are kept on the phone.
