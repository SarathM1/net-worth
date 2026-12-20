# 3. OAuth app published "In production", unverified, with only `drive.file`

Date: 2026-12-20 · Status: accepted · Decided in [Which Google OAuth publishing mode does NetWorth use?](https://github.com/SarathM1/net-worth/issues/10)

## Context

Only the owner signs in to the app. Family members view the Sheet through ordinary Drive sharing and never authorize the app. The Personal user type isn't offered for a Gmail account, so the choice was between External + Testing and External + In production. `drive.file` is a non-sensitive scope.

## Decision

- **The Google Cloud project is `house-hunt`,** kept as NetWorth's project. It's External and **In production**, and has not been submitted for verification.
- **The only scope is `drive.file`.** The connected account's email comes from Drive `about?fields=user(emailAddress)`, not from the `email` scope.
- **No logo, so no brand verification.** Uploading a logo would trigger verification. Branding has the app name "NetWorth", the home page https://sarathm1.github.io/net-worth/ and the privacy policy https://sarathm1.github.io/net-worth/privacy.html (served by GitHub Pages from `/docs` on `main`). The authorized domain is `sarathm1.github.io`. Production can't be published without the home page and privacy policy.
- **Two Android clients:** the existing debug client (`754774385745-lebphfvrs9r553omgh71f5him7863lqp.apps.googleusercontent.com`, package `io.github.sarathm1.networth`, debug SHA-1 `51:78:D9:…:64:56`), and a release client to be created once the final `applicationId` and the release key's SHA-1 exist. Android clients have no secret, so the IDs are safe in the public repo.

## Consequences

- **Observed 2026-12-20 after publishing:** the consent screen shows "NetWorth wants access to your Google Account", has a Privacy Policy link, and shows **no "unverified app" warning**. Create, write and list all work.
- **Testing's 7-day expiry and 100-user cap don't apply.** The cap only covers unapproved sensitive or restricted scopes.
- **Adding any sensitive scope later** (for example full `drive` or `spreadsheets`) would bring back the unverified-app screen and require verification.
- **The two pages must stay online.** Changing the privacy policy's promises means updating `docs/privacy.html`.
