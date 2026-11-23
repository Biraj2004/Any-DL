# Contributing to Any DL

Any DL is maintained by Biraj • Any DL Studio.

Start with the [project README](README.md) and [engineering guides](guide/README.md). Keep changes focused. Preserve existing public-link and download behavior unless the change explicitly updates it. Do not add ads, analytics, YouTube extraction, or broad storage permissions.

## Validate a change

Use JDK 21 and Android SDK Platform 36. Run the relevant checks through the wrapper.

```sh
bash gradlew :app:testDebugUnitTest :app:lintRelease :app:assembleDebug
```

For changes to packaging or signing, also build and inspect the relevant signed release artifact. Add targeted regression coverage for parsing or routing changes. For download or UI changes, include Android versions and device scenarios exercised in the pull request.

Open pull requests against `main` with a description of the user-visible change and verification. Keep private signing material and generated binaries out of Git. Report sensitive issues through the [security policy](SECURITY.md).

Contributions are licensed under [GNU AGPL v3.0](LICENSE).
