# Research: reading and writing the owner's Google Sheet with the narrowest Google permissions

Ticket: [#2](https://github.com/SarathM1/net-worth/issues/2) (parent map [#1](https://github.com/SarathM1/net-worth/issues/1)).
Researched: 2026-12-20. Sources are Google primary docs (developer.android.com, developers.google.com, support.google.com). None of the pages fetched showed a "last updated" date, so read each claim as "true as of 2026-12-20". Where a statement is my inference and not a direct quote, it says **(inference)**. Where only community sources were found, it says **(unverified)**.

Context: Android-only app (Kotlin, Compose, targetSdk 37). One owner records one Snapshot per month, so about 1 write a month plus occasional reads. The Sheet in the owner's Drive is the durable record. Family may get view-only access. The repo is public, so it can hold no secrets, and ideally there is no backend.

---

## 1. Sign-in and authorization APIs on Android

### Two separate flows
- Android docs: "Authentication and authorization calls must be two separate and distinct flows." For authentication they recommend **Credential Manager** (Sign in with Google). For access to Google user data they recommend **`AuthorizationClient`** (Google Identity Services, `play-services-auth`). [developer.android.com/identity/authorization](https://developer.android.com/identity/authorization)
- Legacy Google Sign-In for Android (`GoogleSignInClient`) "was removed from the Google Play services Auth SDK (`play-services-auth`) in version 22.0.0". Credential Manager replaces it. Unlike the old SDK, it does not do auth and authorization in one call. [legacy-gsi-migration](https://developer.android.com/identity/sign-in/legacy-gsi-migration)

### Getting an access token for Sheets/Drive (`AuthorizationClient`)
- Build an `AuthorizationRequest` with the scopes (for example `Scope(DriveScopes.DRIVE_FILE)`) and call `Identity.getAuthorizationClient(activity).authorize(request)`. If `result.hasResolution()`, launch `result.pendingIntent` (consent UI) with `StartIntentSenderForResult`, then read the result with `getAuthorizationResultFromIntent(data)`. Otherwise access is already granted, and `authorizationResult.accessToken` is ready to use as a `Bearer` token against the REST APIs. Dependency in the doc sample: `com.google.android.gms:play-services-auth:22.0.0`. [authorization](https://developer.android.com/identity/authorization)
- Ongoing access with no backend: "call `AuthorizationClient.authorize()` once; in subsequent sessions, and as long as the granted permissions are not removed by the user, call the same method to obtain an access token … without any user interaction." Access tokens last about 1 hour. Play services caches them, and `clearToken()` evicts a bad one. [authorization § Maintain ongoing access](https://developer.android.com/identity/authorization#maintain-access)
- Refresh tokens are only for server-side or offline access, through `requestOfflineAccess(serverClientId)` and `getServerAuthCode()`. Google says: "Don't store refresh tokens on the device … store them on your backend servers." **An on-device app that only calls `authorize()` while the user is using it needs no refresh token, no client secret and no backend.** [authorization](https://developer.android.com/identity/authorization)
- `revokeAccess()` "revokes all scopes previously granted to the user for your application" and clears cached tokens. [authorization § Revoke](https://developer.android.com/identity/authorization)
- The authorization result carries **no identity**. To learn the account's email, either sign in with Credential Manager first, which also sets the default account for later `authorize()` calls, or add the `openid`, `profile` and `email` scopes and call the userinfo endpoint. [authorization § Get user information](https://developer.android.com/identity/authorization)

### Sign in with Google (Credential Manager)
- Dependencies: `androidx.credentials:credentials`, `credentials-play-services-auth` (doc shows `1.7.0-alpha03`) and `com.google.android.libraries.identity.googleid:googleid`. `GetGoogleIdOption` and `GetSignInWithGoogleOption` need `setServerClientId(WEB_CLIENT_ID)`, which is the **Web application** client ID. Credential Manager returns a Google **ID token**, and the docs tell you to validate it "on your relying party server". [credential-manager-siwg-implementation](https://developer.android.com/identity/sign-in/credential-manager-siwg-implementation)
- An ID token is only useful if something verifies it. A backend-less app that only needs Sheets access can skip Credential Manager and use `AuthorizationClient` alone, letting its account chooser pick the account **(inference)**.
- Prerequisite listed for Sign in with Google: "Your brand must be verified for your app name to be visible to users on the Sign in with Google consent screen." [credential-manager-siwg](https://developer.android.com/identity/sign-in/credential-manager-siwg)

### Secrets and backend
- Android OAuth clients are public clients. They "cannot securely store secrets … and as such do not use client secrets." [support.google.com/cloud/answer/15549257](https://support.google.com/cloud/answer/15549257). `client_secret` "does not apply to Android, iOS, or Chrome app clients." [oauth2/native-app](https://developers.google.com/identity/protocols/oauth2/native-app)
- Client IDs, both Android and Web, are identifiers, not secrets. The `WEB_CLIENT_ID` used with Credential Manager is not a secret either **(inference from the public-client model; Google does not say this outright for the web ID)**.
- Custom-URI-scheme redirects are "no longer supported on Android" and loopback redirects are deprecated for Android clients, so the AppAuth-style browser flow is not the path. Use the Play services APIs. [oauth2/native-app](https://developers.google.com/identity/protocols/oauth2/native-app)

### OAuth client setup (package name + SHA-1)
- In Google Auth Platform → Clients, create an **Android** client with the package name and the SHA-1 fingerprint "of the app distribution". With Play App Signing, take the SHA-1 from Play Console (App integrity). Optional "Verify app ownership" works only for Play apps. The same page also says to create a "Web application" client, used as the server client ID. [authorization § Set up](https://developer.android.com/identity/authorization)
- Debug SHA-1: `keytool -list -v -alias androiddebugkey -keystore ~/.android/debug.keystore` (password `android`), or `./gradlew signingReport`. "You should get both the release and debug certificate fingerprints." With Play App Signing, "the upload key certificate will be different than the app signing key certificate." [android/guides/client-auth](https://developers.google.com/android/guides/client-auth)
- An Android client takes **one** package name + SHA-1 pair, so debug and release keys each need their own Android client in the same project **(inference: the form has a single SHA-1 field. Google only says explicitly that production should get its own client)**. [support 15549257](https://support.google.com/cloud/answer/15549257)
- "OAuth 2.0 clients that have been inactive for six months are automatically deleted" (email warning 30 days before). Monthly use keeps the client active. [support 15549257](https://support.google.com/cloud/answer/15549257)

---

## 2. Scopes: `drive.file` vs `spreadsheets` vs `drive`

| Scope | What it permits | Classification |
|---|---|---|
| `drive.file` | "Create new Drive files, or modify existing files, that you open with an app or that the user shares with an app while using the Google Picker API or the app's file picker." Sheets page: "only the Google Drive files the app uses." | **Non-sensitive** (Sheets docs: "Recommended") |
| `spreadsheets` | "view, change, create, and remove **all** of a user's Google Sheets spreadsheets" | **Sensitive** |
| `spreadsheets.readonly` | Read all of the user's spreadsheets | Sensitive |
| `drive` | Full access to all Drive files | **Restricted** |
| `drive.readonly` | Read all Drive files | Restricted |
| `drive.appdata` | App's hidden config folder (not visible to the user in Drive or Sheets) | Non-sensitive |

Sources: [Sheets scopes](https://developers.google.com/workspace/sheets/api/scopes), [Drive scopes](https://developers.google.com/workspace/drive/api/guides/api-specific-auth).

- The Sheets endpoints NetWorth would use accept `drive.file`. Both `spreadsheets.create` and `spreadsheets.values.batchUpdate` list `drive`, `drive.file` and `spreadsheets` as acceptable scopes. [spreadsheets.create](https://developers.google.com/workspace/sheets/api/reference/rest/v4/spreadsheets/create), [values.batchUpdate](https://developers.google.com/workspace/sheets/api/reference/rest/v4/spreadsheets.values/batchUpdate)
- Sheets scopes cover a whole spreadsheet file and "cannot be limited to a specific sheet". [Sheets scopes](https://developers.google.com/workspace/sheets/api/scopes)
- Restricted Drive scopes are limited to certain app categories (backup/sync, productivity/education, reporting/security), and Google tells apps on restricted scopes to consider moving to `drive.file`. [Drive scopes](https://developers.google.com/workspace/drive/api/guides/api-specific-auth)

### Does a `drive.file` app see its Sheet after a reinstall or on a second device?
- Google's Picker docs tie per-file grants to the **Cloud project**. The OAuth client ID and the Picker app ID (the Cloud project number) must be in "the same Google Cloud project … as it's used to authorize access to a user's files". [web-picker guide](https://developers.google.com/workspace/drive/picker/guides/web-picker)
- So access belongs to (Google account, Cloud project), not to a device or install. The same app (same project) signed in as the same account on a reinstall or a second device should still reach the Sheet it created, **provided it knows the spreadsheet ID** (store it, or find it with `files.list` filtered by name or mimeType, which under `drive.file` returns only files the app can access). **(Inference. No Google page says "survives reinstall" in those words. Community reports agree that a *different* project or client loses access: [rclone forum](https://forum.rclone.org/t/google-drive-changing-client-id-and-scope-drive-file-write-access/6693).)**
- Open risks to check in a prototype: (a) whether `revokeAccess()` or the user removing the app at myaccount.google.com also drops the per-file grants. Not documented, so likely yes, and the file would then have to be re-picked. (b) Moving the app to a new Cloud project loses access.

### Android-native picker granting `drive.file` to an existing file
- **Yes, through `AuthorizationClient`.** "You can also use the Google Picker in your Android mobile apps": build an `AuthorizationRequest` with the `drive.file` scope and the resource parameter `PICKER_OAUTH_TRIGGER` (`AuthorizationRequest.ResourceParameter`), set `setOptOutIncludingGrantedScopes(true)` and `Prompt.CONSENT` (optionally `| SELECT_ACCOUNT`). Optional parameters: `PICKER_ALLOW_MULTIPLE`, `PICKER_MIMETYPES`, `PICKER_FILE_IDS`, `PICKER_ALLOW_FOLDER_SELECTION`. The chosen IDs come back as `picked_file_ids` in the `AuthorizationResult`'s token response params. For desktop and mobile, "only the `drive.file` scope is permitted … and it can't be combined with any other scope." [desktop-mobile-picker](https://developers.google.com/workspace/drive/picker/guides/desktop-mobile-picker)
- The page gives no minimum `play-services-auth` version and no Android code sample. It is newer than many community posts, which say no Android picker exists (for example [itnext](https://itnext.io/google-where-is-drive-picker-b5c08aa2d88d)). **Worth a spike.**
- Another path is the Android system file picker (SAF, `ACTION_OPEN_DOCUMENT`) through the Drive app's DocumentsProvider. That gives a `content://` URI, not a Drive file ID or API grant, so it does not help with the Sheets API **(inference)**.

---

## 3. Consent screen, publishing status and verification

### Publishing status and user type ([Manage App Audience, support 15549945](https://support.google.com/cloud/answer/15549945))
- **External + Testing:** "limited to up to 100 test users listed in the OAuth consent screen." "Authorizations by a test user will expire seven days from the time of consent", and offline refresh tokens expire too. The only exemption is an app that asks for just `openid`, `userinfo.email` and `userinfo.profile`. **Sheets or Drive scopes are not exempt.**
  - Does the 7-day expiry hit an Android `AuthorizationClient` flow? The rule is written about *authorizations*, not just refresh tokens, so in Testing the owner would likely be asked to consent again about every 7 days **(inference. Google does not mention Android specifically. Confirm in a prototype)**. [oauth2 overview](https://developers.google.com/identity/protocols/oauth2) states the same 7-day refresh-token rule.
- **External + In production:** open to any Google account. Verification may be needed depending on scopes (below).
- **Internal:** only for a Google Workspace / Cloud Organization's members. Not usable with personal @gmail.com family accounts.
- **Personal (new user type):** "limit[s] authorization requests exclusively to the single Google Account that created the application." "Personal mode apps do not require OAuth app verification, are not subject to the OAuth user cap or 7-day test user token expiration, and do not display the unverified app screen." It is chosen once, "cannot be changed to External or Internal," and other accounts get `client_user_mismatch`. It is set up through the "Personal mode onboarding page". [support 15549945](https://support.google.com/cloud/answer/15549945), [support 15549257](https://support.google.com/cloud/answer/15549257), [support 7454865](https://support.google.com/cloud/answer/7454865)
  - **Unverified:** whether the Personal mode onboarding page lets you create an **Android** client type. No primary page found. Check in the console.

### Verification by scope choice
- **Brand verification:** "All apps that access Google APIs must verify that they accurately represent their identity and intent" (homepage, privacy policy, domain ownership through Search Console). [support 13464321](https://support.google.com/cloud/answer/13464321). Brand verification is needed for the app name to show on the consent screen. [credential-manager-siwg](https://developer.android.com/identity/sign-in/credential-manager-siwg)
- **Non-sensitive only (`drive.file`):** only basic or brand verification. [Sheets scopes](https://developers.google.com/workspace/sheets/api/scopes). No unverified-app screen and no 100-user cap from scopes, because those come only from unapproved sensitive or restricted scopes [support 7454865](https://support.google.com/cloud/answer/7454865) **(inference that a non-sensitive-only app in production without brand verification works, but shows no app name or logo)**.
- **Sensitive (`spreadsheets`):** brand verification plus a justified use case, a demo video of the OAuth flow, and Limited Use compliance. [support 13464321](https://support.google.com/cloud/answer/13464321)
- **Restricted (`drive`):** all of the above plus an "annual security assessment from a Google empanelled group of security assessors" (if data is stored or sent through servers). [support 13464321](https://support.google.com/cloud/answer/13464321), [Sheets scopes](https://developers.google.com/workspace/sheets/api/scopes)
- **Unverified app with sensitive or restricted scopes:** users see the "unverified app" screen. The app is capped at "100 new users in total, after the app presents the unverified app screen", counted over the project's lifetime and never reset. Apps in development "don't need to go through verification unless you decide to launch it to the public." [support 7454865](https://support.google.com/cloud/answer/7454865). So the developer plus a few family accounts *can* use an unverified app, but either in Testing (7-day re-consent) or in Production behind the warning screen and the cap.
- **Unverified:** the exact click-through ("Advanced → Go to app") on the unverified-app screen is not described on the pages fetched.

---

## 4. Sheets API quotas, limits and client library

- Quotas: **300 read and 300 write requests per minute per project; 60 read and 60 write per minute per user per project.** No daily cap for REST calls within those quotas. A batch counts as one request. Free of charge, with no billing on overage. A 429 response means retry with truncated exponential backoff. 2 MB payload recommended. 180 s timeout. A batchUpdate is atomic: one invalid sub-request fails all of them. [Sheets limits](https://developers.google.com/workspace/sheets/api/limits)
- Spreadsheet size: "Up to 20 million cells or 100MB" per spreadsheet. [support.google.com/drive/answer/37603](https://support.google.com/drive/answer/37603). At about 1 Snapshot a month × dozens of Accounts, this is orders of magnitude away.
- 1 write a month plus occasional reads is far below every limit.

### Client library for Kotlin/Android
- **Google API Client Library for Java** (`google-api-client`, plus `google-api-client-android` and generated `google-api-services-sheets` / `-drive`) "runs on Android 4.4 or higher". Google adds: "if a Google Play Services library is available for the Google service you need, use that library instead." No Play services library exists for Sheets, so this or plain REST are the options. [api-client-library/java](https://developers.google.com/api-client-library/java), [GitHub googleapis/google-api-java-client](https://github.com/googleapis/google-api-java-client)
- The Android authorization docs use `DriveScopes.DRIVE_FILE` from the generated Drive library in their samples, but only for the scope string. [authorization](https://developer.android.com/identity/authorization)
- Plain REST (OkHttp, Ktor or Retrofit with `Authorization: Bearer <accessToken>`) against `sheets.googleapis.com/v4` and `www.googleapis.com/drive/v3` works with the same token. Google has no Android-specific recommendation for one over the other **(no primary source found that prefers either)**. Trade-off: the Java client brings generated models and a sizeable dependency (Apache/Google HTTP stacks). REST needs only a few endpoints (`spreadsheets.create`, `values.get`, `values.batchUpdate`, `files.list`, `permissions.create`) and fits coroutines natively.

---

## 5. Sharing the Sheet view-only with family

- **Via API:** `permissions.create` with body `{ "type": "user", "role": "reader", "emailAddress": "…" }`. Accepted scopes are `drive` **or `drive.file`**, so a `drive.file` app can share a file it created. `sendNotificationEmail` defaults to true for users and groups, and `emailMessage` adds text. [permissions.create](https://developers.google.com/workspace/drive/api/reference/rest/v3/permissions/create), [manage-sharing](https://developers.google.com/workspace/drive/api/guides/manage-sharing)
- Roles: `reader`, `commenter`, `writer` (plus owner and organizer types). Expiration dates are supported for `user` and `group`, up to one year out. "Concurrent permission modifications on the same file … aren't supported." [manage-sharing](https://developers.google.com/workspace/drive/api/guides/manage-sharing)
- **Manually:** the owner can share from the Sheets or Drive UI (Share → Viewer). The app needs no extra scope for that. A Sheet the app created through `drive.file` is an ordinary file in the owner's My Drive **(inference)**.
- `spreadsheets` alone does **not** allow `permissions.create`, since only `drive` and `drive.file` are listed. An app on `spreadsheets` would need `drive.file` added, or manual sharing.
- Family viewers open the Sheet in the Sheets app or web with their own accounts. They need no access to the NetWorth app or its OAuth project. If family were to view *inside the app*, each viewer would need their own OAuth grant. Under `drive.file` that grant covers only files the app created or opened *for that viewer*, so they would have to pick the shared file with the Picker first. Under Personal mode they could not authorize at all **(inference)**.

---

## 6. Implications for NetWorth (facts and options, no decision)

**Least-privilege option on the facts:** `drive.file` only, requested through `AuthorizationClient` on-device, with no Credential Manager ID token, no refresh token, no backend and no secret in the repo.
- It is non-sensitive, so it avoids sensitive-scope review, the demo video, the unverified-app screen and the 100-user cap. It covers create, read and write of the app's own Sheet and API sharing through `permissions.create`.
- Trade-offs: the app sees only Sheets it created or that were picked. Re-locating the Sheet after a reinstall or on a second device depends on keeping the same Cloud project and finding the file ID (inferred, not documented). If the grant is revoked, the user must re-pick through the Android Picker flow (`PICKER_OAUTH_TRIGGER`), which is documented but has little field evidence. The user can't point the app at an arbitrary existing Sheet without that Picker.

**Publishing-mode options (pick in a later ticket):**
1. **Personal mode:** only the owner's account. No verification, no 7-day expiry, no warning screen. Can't be changed later. Family can't sign in to the app (they can still view the shared Sheet). Android client support is unverified.
2. **External + Testing:** up to 100 named test users. Consent likely lapses every 7 days, which is unworkable for a monthly app unless the re-consent prompt is acceptable.
3. **External + In production with `drive.file` only:** no scope review. Brand verification (homepage, privacy policy, verified domain) is needed for the app name to show on the consent screen. A GitHub Pages site could host the homepage and policy (inference).
4. **`spreadsheets` (sensitive) instead:** can open any existing Sheet without a picker, but needs sensitive-scope verification or else lives with the unverified screen and 100-user cap. It can't share by API on its own.
5. **`drive` (restricted):** needs a restricted review and possibly a security assessment, and the app category may not qualify. Not proportionate.

**Setup facts that hold regardless:** debug and release SHA-1s each need registering (plus the Play app-signing SHA-1 if shipped through Play). The `applicationId` must be final before release clients are registered (CLAUDE.md notes it must change before Play upload). Clients unused for 6 months are deleted.

## Unverified / open items
- Whether Personal mode supports the Android client type.
- Whether the 7-day Testing expiry forces re-consent in an `AuthorizationClient`-only flow (strongly implied, not stated).
- Whether `drive.file` per-file grants survive `revokeAccess()` or removing the app from the account, and explicit confirmation that they carry across reinstalls and devices in the same project.
- The minimum `play-services-auth` version for `PICKER_OAUTH_TRIGGER`.
- Whether a production app with only non-sensitive scopes and no brand verification shows any warning.
