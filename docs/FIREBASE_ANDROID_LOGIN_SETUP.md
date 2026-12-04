# Firebase Android login setup (Social Agent)

The Android APK currently builds, but Google/Firebase sign-in is unavailable until the Firebase Android configuration is supplied. Without sign-in, the private authenticated ten-agent cloud workflow cannot run.

## 1. Confirm the Android app in Firebase

- Firebase project: `yourthikana-e53a5`
- Android package name: `com.aistudio.socialagent.vrtxqa`
- In Firebase Console, open Project settings → General → Your apps.
- Register this exact Android package if it is not already registered.
- Download its `google-services.json` file.

Firebase Console:
https://console.firebase.google.com/project/yourthikana-e53a5/settings/general

## 2. Add the build signing fingerprints

For the GitHub Actions debug signing key used by Build #93, Firebase Android app settings must include:

**SHA-1**
`4E:DC:9C:91:16:29:15:A1:80:8C:38:66:9A:68:65:C8:37:AB:B1:E2`

**SHA-256**
`FA:AE:D0:68:FE:B0:5A:DE:5C:33:47:D2:89:DE:81:B5:5D:11:0D:F7:7F:67:6A:D3:38:AA:F5:FF:61:9E:6D:19`

Add both under the Firebase Android app's SHA certificate fingerprints, then save.

## 3. Add the JSON as a private GitHub Actions secret

On GitHub mobile:

1. Open https://github.com/anupamsarma997-debug/Agentx/settings/secrets/actions
2. Choose **New repository secret**.
3. Name it exactly `GOOGLE_SERVICES_JSON`.
4. Paste the complete contents of the downloaded `google-services.json` into the secret value.
5. Save the secret.

Do not upload this JSON into the repository and do not send it in chat. The workflow restores it privately during the build.

## 4. Enable Google sign-in

In Firebase Console → Authentication → Sign-in method, enable the Google provider and save.

## 5. Build and verify again

Push a new commit or rerun the Android APK workflow. The log must say:
`Firebase Android configuration restored and validated.`

It must NOT say:
`Firebase config secret is missing; Google sign-in will remain unavailable in this APK.`

Install the new APK, sign in with the founder's verified Google account, and then run **Run all 10 agents**. A successful APK build alone is not proof that the ten-agent workflow has run.

## Security and project separation

This setup only enables authentication for the separate Social Agent app in the `Agentx` repository. It does not change the MyThikana website repository, website data, or website deployment.
